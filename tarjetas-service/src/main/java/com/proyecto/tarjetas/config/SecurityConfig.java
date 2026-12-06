package com.proyecto.tarjetas.config;

import com.proyecto.tarjetas.security.ErrorSeguridadHandler;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    public static final String CABECERA_INTERNA = "X-Internal-Key";

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ErrorSeguridadHandler errores,
                                                   @Value("${internal.api-key}") String claveInterna)
            throws Exception {
        if (claveInterna.length() < 16) {
            throw new IllegalStateException("INTERNAL_API_KEY debe tener al menos 16 caracteres");
        }
        byte[] esperada = claveInterna.getBytes(StandardCharsets.UTF_8);
        http
                // no hay sesión ni cookies, por eso se desactiva CSRF
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // sin esto, un error 400/500 se convertiría en 401 al pasar por /error
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/actuator/health", "/actuator/prometheus").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        // entre servicios: la Gateway no expone /internal
                        .requestMatchers("/internal/**").access((autenticacion, contexto) -> {
                            String recibida = contexto.getRequest().getHeader(CABECERA_INTERNA);
                            return new AuthorizationDecision(recibida != null && MessageDigest.isEqual(
                                    esperada, recibida.getBytes(StandardCharsets.UTF_8)));
                        })
                        .requestMatchers(HttpMethod.POST, "/api/tarjetas/*/usos").hasRole("VALIDADOR")
                        .requestMatchers(HttpMethod.POST, "/api/tarjetas/lotes", "/api/tarjetas/especiales")
                        .hasRole("ADMINISTRADOR")
                        .requestMatchers("/api/**").hasAnyRole("USUARIO", "ADMINISTRADOR")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(errores)
                        .accessDeniedHandler(errores))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(errores)
                        .accessDeniedHandler(errores));
        return http.build();
    }

    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);
        return converter;
    }
}
