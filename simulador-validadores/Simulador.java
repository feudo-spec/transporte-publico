import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Simula los validadores del Metro y Metrobus: cobra pasajes a las tarjetas a través de la API Gateway. */
public class Simulador {

    record Parada(String sistema, String linea, String nombre, BigDecimal tarifa) {
        String estacionRuta() {
            return linea + " · " + nombre;
        }
    }

    static final BigDecimal LINEA_1 = new BigDecimal("0.35");
    static final BigDecimal LINEAS_2_Y_3 = new BigDecimal("0.50");
    static final BigDecimal BUS = new BigDecimal("0.25");
    static final BigDecimal CORREDOR = new BigDecimal("0.75");

    static final List<Parada> PARADAS = List.of(
            metro("Línea 1", LINEA_1, "Albrook", "5 de Mayo", "Lotería", "Santo Tomás", "Iglesia del Carmen",
                    "Vía Argentina", "Fernández de Córdoba", "El Ingenio", "12 de Octubre", "Pueblo Nuevo",
                    "San Miguelito", "Pan de Azúcar", "Los Andes", "San Isidro", "Villa Zaita"),
            metro("Línea 2", LINEAS_2_Y_3, "San Miguelito", "Paraíso", "Cincuentenario", "Villa Lucre", "El Crisol",
                    "Brisas del Golf", "Cerro Viento", "San Antonio", "Pedregal", "Don Bosco", "Corredor Sur",
                    "Las Mañanitas", "Hospital del Este", "Altos de Tocumen", "24 de Diciembre", "Nuevo Tocumen"),
            metro("Línea 3", LINEAS_2_Y_3, "Albrook", "Panamá Pacífico", "Arraiján", "Burunga", "Nuevo Chorrillo",
                    "Ciudad del Futuro"),
            bus("Ruta", BUS, "Albrook – Vía España", "Albrook – Los Andes", "Albrook – Transístmica",
                    "Albrook – Tumba Muerto", "Marañón – Vía Argentina", "Albrook – Panamá Viejo"),
            bus("Corredor Norte", CORREDOR, "Albrook – Brisas del Golf", "Albrook – Villa Zaita"),
            bus("Corredor Sur", CORREDOR, "Albrook – Tocumen", "Albrook – Costa del Este"))
            .stream().flatMap(List::stream).toList();

    static List<Parada> metro(String linea, BigDecimal tarifa, String... estaciones) {
        return List.of(estaciones).stream().map(e -> new Parada("METRO", linea, e, tarifa)).toList();
    }

    static List<Parada> bus(String tipo, BigDecimal tarifa, String... rutas) {
        return List.of(rutas).stream().map(r -> new Parada("METROBUS", tipo, r, tarifa)).toList();
    }

    final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    final String gateway = env("GATEWAY_URL", "http://localhost:8080");
    final String clienteId = env("VALIDADOR_CLIENT_ID", "simulador-validadores");
    final String clienteSecreto = env("VALIDADOR_CLIENT_SECRET", "");
    String token;
    Instant venceToken = Instant.MIN;
    String ultimoCodigo = "";

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && List.of("help", "ayuda", "-h", "--help").contains(args[0])) {
            ayuda();
            System.exit(0);
        }
        if (args.length < 2) {
            ayuda();
            System.exit(1);
        }
        Simulador s = new Simulador();
        if (s.clienteSecreto.isBlank()) {
            salir("Falta VALIDADOR_CLIENT_SECRET (el mismo valor que usa auth-service).");
        }
        String numero = args[1];
        boolean bien = switch (args[0]) {
            case "pasaje" -> s.pasaje(numero, args.length > 2 ? args[2] : null, args.length > 3 ? unir(args, 3) : null);
            case "viajes" -> s.viajes(numero, args.length > 2 ? Integer.parseInt(args[2]) : 5);
            case "repetir" -> s.repetir(numero);
            default -> {
                ayuda();
                yield false;
            }
        };
        System.exit(bien ? 0 : 1);
    }

    boolean pasaje(String numero, String sistema, String lugar) throws Exception {
        Parada parada = elegir(sistema, lugar);
        return cobrar(numero, parada, UUID.randomUUID());
    }

    boolean viajes(String numero, int cantidad) throws Exception {
        int cobrados = 0;
        for (int i = 1; i <= cantidad; i++) {
            System.out.printf("%d/%d  ", i, cantidad);
            if (cobrar(numero, elegir(null, null), UUID.randomUUID())) {
                cobrados++;
            } else if (ultimoCodigo.equals("SALDO_INSUFICIENTE") || ultimoCodigo.equals("OPERACION_INVALIDA")
                    || ultimoCodigo.equals("TARJETA_NO_ENCONTRADA")) {
                System.out.println("Se detienen los viajes.");
                break;
            }
        }
        System.out.printf("%d de %d viajes cobrados%n", cobrados, cantidad);
        return cobrados > 0;
    }

    /** Un validador que no recibió la respuesta reintenta con el mismo idOperacion: no se cobra dos veces. */
    boolean repetir(String numero) throws Exception {
        Parada parada = elegir(null, null);
        UUID idOperacion = UUID.randomUUID();
        System.out.println("Primer envío   (idOperacion " + idOperacion + ")");
        boolean primero = cobrar(numero, parada, idOperacion);
        System.out.println("Mismo envío otra vez");
        boolean segundo = cobrar(numero, parada, idOperacion);
        System.out.println(primero && segundo
                ? "El saldo es el mismo en las dos respuestas: el reintento no cobró otra vez."
                : "Alguno de los dos envíos falló.");
        return primero && segundo;
    }

    boolean cobrar(String numero, Parada parada, UUID idOperacion) throws Exception {
        String cuerpo = """
                {"idOperacion":"%s","monto":%s,"sistema":"%s","estacionRuta":"%s"}"""
                .formatted(idOperacion, parada.tarifa(), parada.sistema(), parada.estacionRuta());
        HttpResponse<String> r = enviarUso(numero, cuerpo);
        String json = r.body();
        if (r.statusCode() == 200) {
            ultimoCodigo = "";
            BigDecimal tarifa = new BigDecimal(campo(json, "montoOriginal"));
            BigDecimal descuento = new BigDecimal(campo(json, "descuentoAplicado"));
            System.out.printf("%s · %s · tarifa %s%s · cobrado %s · saldo %s%n",
                    parada.sistema(), parada.estacionRuta(), dinero(tarifa),
                    descuento.signum() > 0 ? " · descuento " + dinero(descuento) : "",
                    dinero(new BigDecimal(campo(json, "montoDebitado"))),
                    dinero(new BigDecimal(campo(json, "saldoRestante"))));
            return true;
        }
        ultimoCodigo = campo(json, "codigo") == null ? "HTTP_" + r.statusCode() : campo(json, "codigo");
        String mensaje = campo(json, "mensaje");
        System.out.printf("RECHAZADO · %s · %s · %s%n", parada.estacionRuta(), ultimoCodigo,
                mensaje != null ? mensaje : "respuesta " + r.statusCode());
        return false;
    }

    HttpResponse<String> enviarUso(String numero, String cuerpo) throws Exception {
        String ruta = "/api/tarjetas/" + URLEncoder.encode(numero, StandardCharsets.UTF_8) + "/usos";
        for (int intento = 1; ; intento++) {
            HttpRequest pedido = HttpRequest.newBuilder(URI.create(gateway + ruta))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + token())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
                    .build();
            HttpResponse<String> r = enviar(pedido);
            if (r.statusCode() == 401 && intento == 1) {
                venceToken = Instant.MIN;
                continue;
            }
            // la Gateway limita las peticiones por minuto; se espera y se reintenta con el mismo idOperacion
            if (r.statusCode() == 429 && intento <= 3) {
                int espera = r.headers().firstValue("Retry-After").map(Integer::parseInt).orElse(10);
                System.out.printf("(límite de la Gateway, esperando %d s) ", espera);
                Thread.sleep(espera * 1000L);
                continue;
            }
            return r;
        }
    }

    String token() throws Exception {
        if (Instant.now().isBefore(venceToken)) {
            return token;
        }
        String form = "grant_type=client_credentials&client_id=" + URLEncoder.encode(clienteId, StandardCharsets.UTF_8)
                + "&client_secret=" + URLEncoder.encode(clienteSecreto, StandardCharsets.UTF_8);
        HttpResponse<String> r = enviar(HttpRequest.newBuilder(URI.create(gateway + "/api/auth/oauth2/token"))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build());
        if (r.statusCode() != 200) {
            salir("No se pudo obtener el token del validador (" + r.statusCode() + "): " + r.body());
        }
        token = campo(r.body(), "access_token");
        long segundos = Long.parseLong(campo(r.body(), "expires_in"));
        venceToken = Instant.now().plusSeconds(segundos - 30);
        return token;
    }

    HttpResponse<String> enviar(HttpRequest pedido) throws InterruptedException {
        try {
            return http.send(pedido, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            salir("No se pudo conectar con la Gateway en " + gateway + " (" + e.getMessage() + ")");
            return null;
        }
    }

    static Parada elegir(String sistema, String lugar) {
        if (sistema != null) {
            sistema = sistema.toUpperCase(Locale.ROOT);
            if (!sistema.equals("METRO") && !sistema.equals("METROBUS")) {
                salir("El sistema debe ser METRO o METROBUS");
            }
        }
        String s = sistema;
        List<Parada> opciones = PARADAS.stream()
                .filter(p -> s == null || p.sistema().equals(s))
                .filter(p -> lugar == null || simple(p.estacionRuta()).contains(simple(lugar)))
                .toList();
        if (opciones.isEmpty()) {
            salir("No hay ninguna estación o ruta de " + (s == null ? "Metro ni Metrobus" : s) + " que contenga \"" + lugar + "\"");
        }
        return opciones.get(ThreadLocalRandom.current().nextInt(opciones.size()));
    }

    /** Para buscar sin importar mayúsculas ni tildes: "linea 2" encuentra "Línea 2". */
    static String simple(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    static String campo(String json, String nombre) {
        if (json == null) {
            return null;
        }
        Matcher m = Pattern.compile("\"" + nombre + "\"\\s*:\\s*(\"((?:[^\"\\\\]|\\\\.)*)\"|[-0-9.eE]+)").matcher(json);
        if (!m.find()) {
            return null;
        }
        return m.group(2) != null ? m.group(2) : m.group(1);
    }

    static String dinero(BigDecimal valor) {
        return "$" + valor.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    static String unir(String[] args, int desde) {
        return String.join(" ", List.of(args).subList(desde, args.length));
    }

    static String env(String nombre, String porDefecto) {
        String valor = System.getenv(nombre);
        return valor == null || valor.isBlank() ? porDefecto : valor;
    }

    static void salir(String mensaje) {
        System.err.println(mensaje);
        System.exit(1);
    }

    static void ayuda() {
        System.out.println("""
                Simulador de validadores del Metro y Metrobus

                Cobra pasajes a una tarjeta como lo haría un validador en la estación o en el bus.
                El descuento del beneficio de la tarjeta lo aplica el sistema.

                Comandos:

                  help
                      Muestra esta ayuda.

                  pasaje <numero> [METRO|METROBUS] [estación o ruta]
                      Cobra un viaje. Si no indicas el sistema o la estación, se elige al azar.
                      La estación se busca por parte del nombre, sin importar mayúsculas ni tildes.

                  viajes <numero> <cantidad>
                      Cobra varios viajes al azar. Se detiene si la tarjeta se queda sin saldo,
                      está bloqueada o no existe.

                  repetir <numero>
                      Envía dos veces el mismo viaje, como un validador que no recibió respuesta
                      y reintenta. El sistema cobra una sola vez.

                Tarifas:
                  Metro     Línea 1 $0.35 · Líneas 2 y 3 $0.50
                  Metrobus  rutas normales $0.25 · corredores $0.75

                Ejemplos (desde la raíz del proyecto):
                  docker compose run --rm simulador pasaje 48508819 METRO "5 de Mayo"
                  docker compose run --rm simulador pasaje 48508819 METROBUS "Corredor Sur"
                  docker compose run --rm simulador pasaje 48508819 METRO "Línea 2"
                  docker compose run --rm simulador viajes 48508819 10
                  docker compose run --rm simulador repetir 48508819""");
    }
}
