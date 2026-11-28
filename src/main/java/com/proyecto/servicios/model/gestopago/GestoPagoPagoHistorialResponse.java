package com.proyecto.servicios.model.gestopago;

import java.math.BigDecimal;
import java.time.Instant;

import com.proyecto.servicios.entity.gestopago.GestoPagoEstadoPago;

public record GestoPagoPagoHistorialResponse(
        String upc,
        String producto,
        BigDecimal monto,
        Instant fecha,
        Instant fechaCreacion,
        GestoPagoEstadoPago estatus,
        Integer tipoFront) {
}
