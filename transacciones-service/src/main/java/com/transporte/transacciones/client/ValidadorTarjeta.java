package com.transporte.transacciones.client;

import com.transporte.transacciones.exception.ApiException;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class ValidadorTarjeta {

    private static final Logger log = LoggerFactory.getLogger(ValidadorTarjeta.class);

    private final TarjetasClient client;

    public ValidadorTarjeta(TarjetasClient client) {
        this.client = client;
    }

    // tarjetas-service decide si quien pregunta es el dueno, el titular de su familia o un admin
    public TarjetaInfo exigirVisible(Long idTarjeta, String token) {
        TarjetaInfo tarjeta;
        try {
            tarjeta = client.obtener(idTarjeta, "Bearer " + token);
        } catch (FeignException.NotFound e) {
            throw new ApiException(HttpStatus.NOT_FOUND, "TARJETA_NO_ENCONTRADA", "La tarjeta no existe");
        } catch (FeignException.Forbidden e) {
            throw new ApiException(HttpStatus.FORBIDDEN, "TARJETA_AJENA",
                    "La tarjeta no es suya ni de un dependiente de su cuenta familiar");
        } catch (FeignException e) {
            throw noDisponible(idTarjeta, e);
        }
        if (tarjeta == null || tarjeta.idTarjeta() == null) {
            throw noDisponible(idTarjeta, null);
        }
        return tarjeta;
    }

    private ApiException noDisponible(Long idTarjeta, Exception causa) {
        log.error("No se pudo consultar la tarjeta {} en tarjetas-service", idTarjeta, causa);
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICIO_NO_DISPONIBLE",
                "No se pudo validar la tarjeta, intente más tarde");
    }
}
