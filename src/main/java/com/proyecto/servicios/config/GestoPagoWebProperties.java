package com.proyecto.servicios.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "gestopago.web")
public record GestoPagoWebProperties(List<String> allowedOrigins) {
    public GestoPagoWebProperties {
        allowedOrigins = allowedOrigins == null
                ? List.of("http://localhost:5173")
                : List.copyOf(allowedOrigins);
    }
}
