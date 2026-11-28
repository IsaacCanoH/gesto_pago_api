package com.proyecto.servicios.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@ConfigurationProperties(prefix = "gestopago.seguridad")
public record GestoPagoLimitesProperties(List<String> trustedProxies, Boolean requireHttps) {
    public GestoPagoLimitesProperties(List<String> trustedProxies) {
        this(trustedProxies, false);
    }

    @ConstructorBinding
    public GestoPagoLimitesProperties {
        requireHttps = requireHttps == null ? false : requireHttps;
        trustedProxies = trustedProxies == null ? List.of() : List.copyOf(trustedProxies);
    }
}
