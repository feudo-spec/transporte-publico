package com.transporte.beneficios.config;

import com.transporte.beneficios.security.ErrorSeguridadHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String USUARIO = "USUARIO";
    private static final String ADMIN = "ADMINISTRADOR";

    // el orden importa: se aplica la primera regla que coincide
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ErrorSeguridadHandler errores) throws Exception {
        http
                // no hay sesion ni cookies, por eso se desactiva CSRF
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/prometheus").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/beneficios/tipos").hasAnyRole(USUARIO, ADMIN)
                        .requestMatchers("/api/beneficios/tipos/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/beneficios/solicitudes").hasRole(USUARIO)
                        .requestMatchers(HttpMethod.GET, "/api/beneficios/solicitudes/mias",
                                "/api/beneficios/asignados/mios").hasAnyRole(USUARIO, ADMIN)
                        // el servicio revisa que la solicitud sea del usuario si no es admin
                        .requestMatchers(HttpMethod.GET, "/api/beneficios/solicitudes/*",
                                "/api/beneficios/solicitudes/*/documento").hasAnyRole(USUARIO, ADMIN)
                        .requestMatchers("/api/beneficios/**").hasRole(ADMIN)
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
