package com.proyecto.servicios.model.gestopago;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GestoPagoLoginRequest(
        @NotBlank(message = "es obligatorio")
        @Size(max = 150, message = "no debe superar 150 caracteres")
        @Email(message = "debe tener un formato válido") String correo,
        @NotBlank(message = "es obligatoria")
        @Size(max = 128, message = "no debe superar 128 caracteres") String contrasena) {
    public GestoPagoLoginRequest {
        correo = TextoRecortable.trim(correo);
    }
}
