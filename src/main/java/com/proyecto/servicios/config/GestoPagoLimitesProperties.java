package com.proyecto.servicios.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@ConfigurationProperties(prefix = "gestopago.seguridad")
public record GestoPagoLimitesProperties(List<String> trustedProxies, Boolean requireHttps, Boolean railwayEdge) {
    public GestoPagoLimitesProperties(List<String> trustedProxies) {
        this(trustedProxies, false, false);
    }

    public GestoPagoLimitesProperties(List<String> trustedProxies, Boolean requireHttps) {
        this(trustedProxies, requireHttps, false);
    }

    @ConstructorBinding
    public GestoPagoLimitesProperties {
        requireHttps = requireHttps == null ? false : requireHttps;
        railwayEdge = railwayEdge == null ? false : railwayEdge;
        if (railwayEdge && !requireHttps) {
            throw new IllegalArgumentException("El proxy de Railway requiere mantener HTTPS activo");
        }
        trustedProxies = trustedProxies == null ? List.of() : List.copyOf(trustedProxies);
    }
}
