package com.proyecto.servicios.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@ConfigurationProperties(prefix = "gestopago.totp")
public class GestoPagoTotpProperties {
    private String key = "";
}
