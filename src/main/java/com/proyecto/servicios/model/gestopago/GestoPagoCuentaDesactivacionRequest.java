package com.proyecto.servicios.model.gestopago;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record GestoPagoCuentaDesactivacionRequest(
        @NotNull(message = "es obligatorio")
        @Positive(message = "debe ser mayor que cero") Integer idCuenta) {
}
