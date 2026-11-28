package com.proyecto.servicios.config;

import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "gestopago.web.sesion")
public record GestoPagoWebSessionProperties(Boolean secure, String sameSite) {
    public GestoPagoWebSessionProperties {
        secure = secure == null ? true : secure;
        sameSite = sameSite == null ? "Lax" : sameSite;
        if (!Set.of("Strict", "Lax", "None").contains(sameSite) || (!secure && "None".equals(sameSite))) {
            throw new IllegalArgumentException("Configuración de cookies inválida");
        }
    }

    public String refreshName() {
        return secure ? "__Host-GestoPagoRefresh" : "GestoPagoRefresh";
    }

    public String csrfName() {
        return secure ? "__Host-GestoPagoCsrf" : "GestoPagoCsrf";
    }
}
