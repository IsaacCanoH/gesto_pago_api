package com.proyecto.servicios.model.gestopago;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record GestoPagoReemplazoSesionRequest(
        @NotBlank(message = "es obligatoria")
        @Pattern(regexp = "[A-Za-z0-9_-]{43}", message = "no es válida") String confirmacion) {
    @Override
    public String toString() {
        return "GestoPagoReemplazoSesionRequest";
    }
}
