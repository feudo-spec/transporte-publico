package com.transporte.beneficios.client;

import com.transporte.beneficios.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class TarjetaClient {

    private static final Logger log = LoggerFactory.getLogger(TarjetaClient.class);

    private final RestClient tarjetasRestClient;

    public TarjetaClient(RestClient tarjetasRestClient) {
        this.tarjetasRestClient = tarjetasRestClient;
    }

    // se reenvia el token del usuario para que tarjetas-service sepa quien pregunta
    public TarjetaInfo obtener(Long idTarjeta, String tokenUsuario) {
        try {
            TarjetaInfo tarjeta = tarjetasRestClient.get()
                    .uri("/api/tarjetas/{id}", idTarjeta)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenUsuario)
                    .retrieve()
                    .body(TarjetaInfo.class);
            if (tarjeta == null) {
                throw noDisponible(null);
            }
            return tarjeta;
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "TARJETA_NO_ENCONTRADA", "La tarjeta no existe");
        } catch (HttpClientErrorException.Forbidden ex) {
            throw new ApiException(HttpStatus.FORBIDDEN, "TARJETA_AJENA", "La tarjeta no pertenece al usuario");
        } catch (RestClientException ex) {
            throw noDisponible(ex);
        }
    }

    private ApiException noDisponible(Exception causa) {
        log.error("No se pudo consultar tarjetas-service", causa);
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICIO_NO_DISPONIBLE",
                "No se pudo validar la tarjeta, intente más tarde");
    }
}
