package com.proyecto.servicios.model.gestopago;

import java.util.List;
import java.util.Map;

public record BrevoCorreoRequest(Remitente sender, List<Destinatario> to, String subject,
        String htmlContent, String textContent, Map<String, String> headers) {
    public record Remitente(String email, String name) {}
    public record Destinatario(String email) {}
    public record Respuesta(String messageId) {}
}
