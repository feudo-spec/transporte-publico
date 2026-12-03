package com.proyecto.recargas.pasarela;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

@Slf4j
@Component
public class PaypalClient {

    private final PaypalProperties propiedades;
    private final RestClient http;
    private final ObjectMapper objectMapper;

    private String tokenAcceso;
    private Instant tokenVence = Instant.EPOCH;

    public PaypalClient(PaypalProperties propiedades, ObjectMapper objectMapper) {
        this.propiedades = propiedades;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(5));
        fabrica.setReadTimeout(Duration.ofSeconds(20));
        this.http = RestClient.builder().baseUrl(propiedades.url()).requestFactory(fabrica).build();
    }

    // crea la orden y devuelve el link donde el usuario aprueba el pago con su cuenta PayPal.
    // PayPal-Request-Id hace que si se manda dos veces la misma recarga, PayPal devuelva la misma orden
    public OrdenCreada crearOrden(UUID idRecarga, BigDecimal monto) {
        String recarga = idRecarga.toString();
        Map<String, Object> contexto = Map.of(
                "brand_name", "Tarjeta de Transporte",
                "user_action", "PAY_NOW",
                "shipping_preference", "NO_SHIPPING",
                "return_url", propiedades.urlFront() + "/recargas/paypal/retorno?recarga=" + recarga,
                "cancel_url", propiedades.urlFront() + "/recargas/paypal/cancelado?recarga=" + recarga);
        Map<String, Object> cuerpo = Map.of(
                "intent", "CAPTURE",
                "purchase_units", List.of(Map.of(
                        "reference_id", recarga,
                        "description", "Recarga de tarjeta de transporte",
                        "amount", Map.of("currency_code", propiedades.moneda(), "value", valor(monto)))),
                "payment_source", Map.of("paypal", Map.of("experience_context", contexto)));
        JsonNode orden = llamar("crear la orden", () -> http.post()
                .uri("/v2/checkout/orders")
                .headers(h -> cabeceras(h, recarga))
                .body(cuerpo)
                .retrieve()
                .body(JsonNode.class));
        String url = null;
        for (JsonNode link : orden.path("links")) {
            if ("payer-action".equals(link.path("rel").asString()) || "approve".equals(link.path("rel").asString())) {
                url = link.path("href").asString();
            }
        }
        return new OrdenCreada(orden.path("id").asString(), url);
    }

    public ResultadoCobro capturar(UUID idRecarga, String idOrden) {
        JsonNode orden;
        try {
            orden = llamar("capturar la orden", () -> http.post()
                    .uri("/v2/checkout/orders/{id}/capture", idOrden)
                    .headers(h -> cabeceras(h, "captura-" + idRecarga))
                    .body(Map.of())
                    .retrieve()
                    .body(JsonNode.class));
        } catch (HttpClientErrorException e) {
            String issue = issue(e);
            if ("ORDER_NOT_APPROVED".equals(issue) || "PAYER_ACTION_REQUIRED".equals(issue)) {
                return ResultadoCobro.sinAprobar();
            }
            if ("ORDER_ALREADY_CAPTURED".equals(issue)) {
                orden = consultarOrden(idOrden);
            } else if (e.getStatusCode().value() == 404) {
                return ResultadoCobro.rechazado("La orden de PayPal ya no existe o venció");
            } else {
                return ResultadoCobro.rechazado(motivo(e));
            }
        }

        JsonNode captura = orden.path("purchase_units").path(0).path("payments").path("captures").path(0);
        if ("COMPLETED".equals(captura.path("status").asString())) {
            JsonNode cuenta = orden.path("payment_source").path("paypal");
            String idPagador = cuenta.path("account_id").asString(orden.path("payer").path("payer_id").asString());
            String correo = cuenta.path("email_address").asString(orden.path("payer").path("email_address").asString());
            return ResultadoCobro.aprobado(captura.path("id").asString(), new ResultadoCobro.Pagador(idPagador, correo));
        }
        String codigo = captura.path("processor_response").path("response_code").asString("");
        return ResultadoCobro.rechazado("Pago rechazado por PayPal (" + captura.path("status").asString(orden.path("status").asString())
                + (codigo.isEmpty() ? "" : ", código " + codigo) + ")");
    }

    private JsonNode consultarOrden(String idOrden) {
        return llamar("consultar la orden", () -> http.get()
                .uri("/v2/checkout/orders/{id}", idOrden)
                .headers(h -> cabeceras(h, null))
                .retrieve()
                .body(JsonNode.class));
    }

    public void reembolsar(UUID idRecarga, String referencia) {
        llamar("reembolsar el cobro", () -> http.post()
                .uri("/v2/payments/captures/{id}/refund", referencia)
                .headers(h -> cabeceras(h, "reembolso-" + idRecarga))
                .body(Map.of())
                .retrieve()
                .toBodilessEntity());
    }

    private <T> T llamar(String accion, Supplier<T> llamada) {
        if (!propiedades.configurada()) {
            throw new PasarelaNoDisponibleException("La pasarela de pago no está configurada (PAYPAL_CLIENT_ID)");
        }
        try {
            return llamada.get();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 401) {
                tokenVence = Instant.EPOCH;
                log.error("PayPal rechazó las credenciales al {}: {}", accion, e.getResponseBodyAsString());
                throw new PasarelaNoDisponibleException("La pasarela de pago rechazó las credenciales", e);
            }
            if (e.getStatusCode().value() == 403) {
                log.error("La app de PayPal no tiene permiso para {}: {}", accion, e.getResponseBodyAsString());
                throw new PasarelaNoDisponibleException("La app de PayPal no tiene permiso para " + accion, e);
            }
            throw e;
        } catch (RestClientResponseException e) {
            throw new PasarelaNoDisponibleException("PayPal respondió con error al " + accion, e);
        } catch (RestClientException e) {
            throw new PasarelaNoDisponibleException("No se pudo conectar con PayPal al " + accion, e);
        }
    }

    private void cabeceras(HttpHeaders h, String idPeticion) {
        h.setBearerAuth(tokenAcceso());
        h.setContentType(MediaType.APPLICATION_JSON);
        if (idPeticion != null) {
            h.set("PayPal-Request-Id", idPeticion);
        }
    }

    private synchronized String tokenAcceso() {
        if (tokenAcceso != null && Instant.now().isBefore(tokenVence)) {
            return tokenAcceso;
        }
        MultiValueMap<String, String> formulario = new LinkedMultiValueMap<>();
        formulario.add("grant_type", "client_credentials");
        JsonNode respuesta = http.post()
                .uri("/v1/oauth2/token")
                .headers(h -> h.setBasicAuth(propiedades.clientId(), propiedades.clientSecret()))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(formulario)
                .retrieve()
                .body(JsonNode.class);
        tokenAcceso = respuesta.path("access_token").asString();
        // se renueva un minuto antes de que venza
        tokenVence = Instant.now().plusSeconds(respuesta.path("expires_in").asLong(300) - 60);
        return tokenAcceso;
    }

    private String issue(HttpClientErrorException e) {
        try {
            return objectMapper.readTree(e.getResponseBodyAsString()).path("details").path(0).path("issue").asString("");
        } catch (RuntimeException ex) {
            return "";
        }
    }

    private String motivo(HttpClientErrorException e) {
        try {
            JsonNode error = objectMapper.readTree(e.getResponseBodyAsString());
            JsonNode detalle = error.path("details").path(0);
            String issue = detalle.path("issue").asString(error.path("name").asString("ERROR"));
            String descripcion = detalle.path("description").asString(error.path("message").asString(""));
            return recortar("Pago rechazado por PayPal: " + issue + (descripcion.isEmpty() ? "" : " - " + descripcion));
        } catch (RuntimeException ex) {
            return "Pago rechazado por PayPal (HTTP " + e.getStatusCode().value() + ")";
        }
    }

    private static String recortar(String texto) {
        return texto.length() <= 255 ? texto : texto.substring(0, 255);
    }

    private static String valor(BigDecimal monto) {
        return monto.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
