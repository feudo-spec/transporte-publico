package com.transporte.gateway.limite;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "gateway.limite")
public record LimiteProperties(int porMinuto, int autenticacionPorMinuto, List<String> rutasAutenticacion) {
}
