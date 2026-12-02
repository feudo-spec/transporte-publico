package com.transporte.beneficios.client;

import com.transporte.beneficios.exception.ApiException;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class TarjetaClient {

    private static final Logger log = LoggerFactory.getLogger(TarjetaClient.class);

    private final TarjetasApi api;

    public TarjetaClient(TarjetasApi api) {
        this.api = api;
    }

    // se reenvia el token del usuario para que tarjetas-service sepa quien pregunta
    public TarjetaInfo obtener(Long idTarjeta, String tokenUsuario) {
        TarjetaInfo tarjeta;
        try {
            tarjeta = api.obtener(idTarjeta, "Bearer " + tokenUsuario);
        } catch (FeignException.NotFound ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "TARJETA_NO_ENCONTRADA", "La tarjeta no existe");
        } catch (FeignException.Forbidden ex) {
            throw new ApiException(HttpStatus.FORBIDDEN, "TARJETA_AJENA", "La tarjeta no pertenece al usuario");
        } catch (FeignException ex) {
            throw noDisponible(ex);
        }
        if (tarjeta == null) {
            throw noDisponible(null);
        }
        return tarjeta;
    }

    private ApiException noDisponible(Exception causa) {
        log.error("No se pudo consultar tarjetas-service", causa);
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICIO_NO_DISPONIBLE",
                "No se pudo validar la tarjeta, intente más tarde");
    }
}
