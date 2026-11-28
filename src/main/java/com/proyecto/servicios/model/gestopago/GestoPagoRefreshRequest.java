package com.proyecto.servicios.model.gestopago;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record GestoPagoRefreshRequest(
        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "[A-Za-z0-9_-]{43}", message = "tiene un formato inválido") String refreshToken) {
    @Override
    public String toString() {
        return "GestoPagoRefreshRequest";
    }
}
