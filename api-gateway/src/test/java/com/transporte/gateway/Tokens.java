package com.transporte.gateway;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

class Tokens {

    static final String SECRETO = "secreto-de-pruebas-0123456789-0123456789";

    static String valido(String usuario) {
        return firmar(SECRETO, "auth-service", usuario, Instant.now().plusSeconds(600));
    }

    static String vencido(String usuario) {
        return firmar(SECRETO, "auth-service", usuario, Instant.now().minusSeconds(600));
    }

    static String otroEmisor(String usuario) {
        return firmar(SECRETO, "otro", usuario, Instant.now().plusSeconds(600));
    }

    static String otraFirma(String usuario) {
        return firmar("otro-secreto-que-no-es-el-de-la-gateway-123", "auth-service", usuario,
                Instant.now().plusSeconds(600));
    }

    private static String firmar(String secreto, String emisor, String usuario, Instant vence) {
        try {
            JWTClaimsSet claims = new JWTClaimsSet.Builder()
                    .subject(usuario)
                    .issuer(emisor)
                    .issueTime(new Date())
                    .expirationTime(Date.from(vence))
                    .claim("roles", List.of("USUARIO"))
                    .build();
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
            jwt.sign(new MACSigner(secreto.getBytes(StandardCharsets.UTF_8)));
            return jwt.serialize();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
