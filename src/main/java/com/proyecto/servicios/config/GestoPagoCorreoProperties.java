package com.proyecto.servicios.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "gestopago.correo")
public class GestoPagoCorreoProperties {
    private String apiKey = "";
    private String senderEmail = "";
    private String senderName = "Gesto Pago";

    public boolean configurado() {
        return apiKey != null && !apiKey.isBlank() && senderEmail != null && !senderEmail.isBlank();
    }
}
