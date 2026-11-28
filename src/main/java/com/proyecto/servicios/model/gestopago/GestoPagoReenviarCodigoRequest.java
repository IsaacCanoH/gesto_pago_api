package com.proyecto.servicios.model.gestopago;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record GestoPagoReenviarCodigoRequest(
        @NotNull(message = "es obligatorio") UUID idVerificacion) {
}
