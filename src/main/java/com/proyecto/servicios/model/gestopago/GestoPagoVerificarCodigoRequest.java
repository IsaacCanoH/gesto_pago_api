package com.proyecto.servicios.model.gestopago;

import java.util.UUID;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record GestoPagoVerificarCodigoRequest(
        @NotNull(message = "es obligatorio") UUID idVerificacion,
        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "[0-9]{6}", message = "debe contener seis dígitos") String codigo,
        GestoPagoPlataforma plataforma) {

    public GestoPagoVerificarCodigoRequest(UUID idVerificacion, String codigo) {
        this(idVerificacion, codigo, null);
    }

    @Override
    public String toString() {
        return "GestoPagoVerificarCodigoRequest";
    }
}
