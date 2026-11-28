package com.proyecto.servicios.config;

import java.net.URI;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "gestopago.web")
public record GestoPagoWebProperties(List<String> allowedOrigins) {
    public GestoPagoWebProperties {
        allowedOrigins = allowedOrigins == null
                ? List.of("http://localhost:5173")
                : List.copyOf(allowedOrigins);
        for (String origin : allowedOrigins) {
            URI uri = URI.create(origin);
            if (!List.of("https", "http").contains(uri.getScheme()) || uri.getHost() == null
                    || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null
                    || (uri.getPath() != null && !uri.getPath().isEmpty())) {
                throw new IllegalArgumentException("El origen web debe ser una URL HTTP o HTTPS sin ruta ni comodines");
            }
        }
    }
}
