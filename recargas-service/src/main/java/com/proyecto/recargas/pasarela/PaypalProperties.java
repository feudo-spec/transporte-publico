package com.proyecto.recargas.pasarela;

import org.springframework.boot.context.properties.ConfigurationProperties;

// urlFront: a donde PayPal devuelve al usuario despues de aprobar o cancelar
@ConfigurationProperties(prefix = "paypal")
public record PaypalProperties(String url, String clientId, String clientSecret, String moneda, String urlFront) {

    public boolean configurada() {
        return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
    }
}
