package com.proyecto.servicios.model.gestopago;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record GestoPagoRegistroCorreoRequest(
        @NotBlank @Size(max = 100) @Email
        @Pattern(regexp = "(?i)^[^@\\s]+@gmail\\.com$") String correo) {
    public record Confirmar(@NotNull UUID idVerificacion,
            @NotBlank @Pattern(regexp = "[0-9]{6}") String codigo) {
        @Override
        public String toString() { return "Confirmar[protegido]"; }
    }
}
