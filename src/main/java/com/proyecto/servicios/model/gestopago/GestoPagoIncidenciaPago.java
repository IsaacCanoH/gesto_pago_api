package com.proyecto.servicios.model.gestopago;

public record GestoPagoIncidenciaPago(
        String mensajeProveedor,
        String detalleComunicacion,
        Integer codigoHttpProveedor) {
}
