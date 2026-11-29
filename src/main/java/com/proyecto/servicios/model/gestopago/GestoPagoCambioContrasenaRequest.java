package com.proyecto.servicios.model.gestopago;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GestoPagoCambioContrasenaRequest(
        @NotBlank(message = "es obligatoria") @Size(max = 64) String contrasenaActual,
        @NotBlank(message = "es obligatoria") @Size(min = 8, max = 8, message = "debe tener exactamente 8 caracteres") String contrasenaNueva) {
}
