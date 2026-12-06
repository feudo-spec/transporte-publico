package com.proyecto.recargas.pasarela;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;

// PayPal falso con las respuestas que documenta PayPal para el sandbox
class PaypalClientTest {

    private HttpServer servidor;
    private final Map<String, Respuesta> respuestas = new ConcurrentHashMap<>();
    private final List<String> llamadas = new CopyOnWriteArrayList<>();
    private final Map<String, String> idsPeticion = new ConcurrentHashMap<>();
    private final Map<String, String> cuerpos = new ConcurrentHashMap<>();
    private PaypalClient cliente;

    record Respuesta(int status, String cuerpo) {
    }

    @BeforeEach
    void iniciar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", this::responder);
        servidor.start();
        respuestas.put("POST /v1/oauth2/token", new Respuesta(200, "{\"access_token\":\"acceso\",\"expires_in\":32400}"));
        cliente = crear("cliente", "secreto");
    }

    @AfterEach
    void detener() {
        servidor.stop(0);
    }

    @Test
    void creaLaOrdenConElIdDeLaRecargaYDevuelveElLink() {
        respuestas.put("POST /v2/checkout/orders", new Respuesta(200, """
                {"id":"ORDEN-1","status":"PAYER_ACTION_REQUIRED","links":[
                {"href":"https://api.sandbox.paypal.com/v2/checkout/orders/ORDEN-1","rel":"self"},
                {"href":"https://www.sandbox.paypal.com/checkoutnow?token=ORDEN-1","rel":"payer-action"}]}"""));
        UUID recarga = UUID.randomUUID();

        OrdenCreada orden = cliente.crearOrden(recarga, new BigDecimal("5"));

        assertEquals("ORDEN-1", orden.id());
        assertEquals("https://www.sandbox.paypal.com/checkoutnow?token=ORDEN-1", orden.urlAprobacion());
        assertEquals(recarga.toString(), idsPeticion.get("POST /v2/checkout/orders"));
        String cuerpo = cuerpos.get("POST /v2/checkout/orders");
        assertTrue(cuerpo.contains("\"value\":\"5.00\""));
        assertTrue(cuerpo.contains("\"currency_code\":\"USD\""));
        assertTrue(cuerpo.contains("http://localhost:5173/recargas/paypal/retorno?recarga=" + recarga));
        assertTrue(cuerpo.contains("http://localhost:5173/recargas/paypal/cancelado?recarga=" + recarga));
    }

    @Test
    void capturaAprobadaDevuelveLaReferenciaYElPagador() {
        respuestas.put("POST /v2/checkout/orders/ORDEN-1/capture", new Respuesta(201, """
                {"id":"ORDEN-1","status":"COMPLETED","payment_source":{"paypal":{"account_id":"PAYER-1",
                "email_address":"comprador@personal.example.com"}},"purchase_units":[{"payments":{"captures":[
                {"id":"CAPTURA-1","status":"COMPLETED"}]}}]}"""));
        UUID recarga = UUID.randomUUID();

        ResultadoCobro cobro = cliente.capturar(recarga, "ORDEN-1");

        assertEquals(ResultadoCobro.Estado.APROBADO, cobro.estado());
        assertEquals("CAPTURA-1", cobro.referencia());
        assertEquals(new ResultadoCobro.Pagador("PAYER-1", "comprador@personal.example.com"), cobro.pagador());
        assertEquals("captura-" + recarga, idsPeticion.get("POST /v2/checkout/orders/ORDEN-1/capture"));
    }

    @Test
    void sinAprobarTodaviaNoEsRechazo() {
        respuestas.put("POST /v2/checkout/orders/ORDEN-1/capture", new Respuesta(422, """
                {"name":"UNPROCESSABLE_ENTITY","details":[{"issue":"ORDER_NOT_APPROVED"}]}"""));

        assertEquals(ResultadoCobro.Estado.SIN_APROBAR, cliente.capturar(UUID.randomUUID(), "ORDEN-1").estado());
    }

    @Test
    void siYaEstabaCapturadaSeConsultaLaOrden() {
        respuestas.put("POST /v2/checkout/orders/ORDEN-1/capture", new Respuesta(422, """
                {"name":"UNPROCESSABLE_ENTITY","details":[{"issue":"ORDER_ALREADY_CAPTURED"}]}"""));
        respuestas.put("GET /v2/checkout/orders/ORDEN-1", new Respuesta(200, """
                {"id":"ORDEN-1","status":"COMPLETED","payer":{"payer_id":"PAYER-2","email_address":"otro@example.com"},
                "purchase_units":[{"payments":{"captures":[{"id":"CAPTURA-2","status":"COMPLETED"}]}}]}"""));

        ResultadoCobro cobro = cliente.capturar(UUID.randomUUID(), "ORDEN-1");

        assertEquals(ResultadoCobro.Estado.APROBADO, cobro.estado());
        assertEquals("CAPTURA-2", cobro.referencia());
        assertEquals("PAYER-2", cobro.pagador().id());
    }

    @Test
    void instrumentoDeclinadoEsRechazoConElMotivo() {
        respuestas.put("POST /v2/checkout/orders/ORDEN-1/capture", new Respuesta(422, """
                {"name":"UNPROCESSABLE_ENTITY","details":[{"issue":"INSTRUMENT_DECLINED",
                "description":"The instrument presented was declined."}]}"""));

        ResultadoCobro cobro = cliente.capturar(UUID.randomUUID(), "ORDEN-1");

        assertEquals(ResultadoCobro.Estado.RECHAZADO, cobro.estado());
        assertTrue(cobro.motivo().contains("INSTRUMENT_DECLINED"));
    }

    @Test
    void ordenQueYaNoExisteEsRechazo() {
        respuestas.put("POST /v2/checkout/orders/ORDEN-X/capture", new Respuesta(404, "{\"name\":\"RESOURCE_NOT_FOUND\"}"));

        assertEquals(ResultadoCobro.Estado.RECHAZADO, cliente.capturar(UUID.randomUUID(), "ORDEN-X").estado());
    }

    @Test
    void error500OCredencialesMalasEsPasarelaNoDisponible() {
        respuestas.put("POST /v2/checkout/orders", new Respuesta(500, "{}"));
        assertThrows(PasarelaNoDisponibleException.class,
                () -> cliente.crearOrden(UUID.randomUUID(), BigDecimal.ONE));

        respuestas.put("POST /v1/oauth2/token", new Respuesta(401, "{\"error\":\"invalid_client\"}"));
        PaypalClient malo = crear("cliente", "otro");
        assertThrows(PasarelaNoDisponibleException.class, () -> malo.crearOrden(UUID.randomUUID(), BigDecimal.ONE));
    }

    @Test
    void sinCredencialesNoLlamaAPaypal() {
        PaypalClient sinConfigurar = crear("", "");

        assertThrows(PasarelaNoDisponibleException.class,
                () -> sinConfigurar.crearOrden(UUID.randomUUID(), BigDecimal.ONE));
        assertTrue(llamadas.isEmpty());
    }

    @Test
    void elTokenDeAccesoSePideUnaSolaVez() {
        respuestas.put("POST /v2/checkout/orders", new Respuesta(200, "{\"id\":\"O\",\"links\":[]}"));

        cliente.crearOrden(UUID.randomUUID(), BigDecimal.ONE);
        cliente.crearOrden(UUID.randomUUID(), BigDecimal.ONE);

        assertEquals(1, llamadas.stream().filter(l -> l.equals("POST /v1/oauth2/token")).count());
    }

    @Test
    void reembolsaLaCaptura() {
        respuestas.put("POST /v2/payments/captures/CAPTURA-1/refund", new Respuesta(201, "{\"status\":\"COMPLETED\"}"));
        UUID recarga = UUID.randomUUID();

        cliente.reembolsar(recarga, "CAPTURA-1");

        assertEquals("reembolso-" + recarga, idsPeticion.get("POST /v2/payments/captures/CAPTURA-1/refund"));
    }

    private PaypalClient crear(String id, String secreto) {
        PaypalProperties propiedades = new PaypalProperties(
                "http://127.0.0.1:" + servidor.getAddress().getPort(), id, secreto, "USD", "http://localhost:5173");
        return new PaypalClient(propiedades, JsonMapper.builder().build());
    }

    private void responder(HttpExchange intercambio) throws IOException {
        String clave = intercambio.getRequestMethod() + " " + intercambio.getRequestURI().getPath();
        llamadas.add(clave);
        cuerpos.put(clave, new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        String idPeticion = intercambio.getRequestHeaders().getFirst("PayPal-Request-Id");
        if (idPeticion != null) {
            idsPeticion.put(clave, idPeticion);
        }
        Respuesta respuesta = respuestas.getOrDefault(clave, new Respuesta(404, "{}"));
        byte[] cuerpo = respuesta.cuerpo().getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().add("Content-Type", "application/json");
        intercambio.sendResponseHeaders(respuesta.status(), cuerpo.length);
        try (OutputStream salida = intercambio.getResponseBody()) {
            salida.write(cuerpo);
        }
    }
}
