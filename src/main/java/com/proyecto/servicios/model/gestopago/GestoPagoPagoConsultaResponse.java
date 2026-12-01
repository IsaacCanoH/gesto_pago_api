package com.proyecto.servicios.model.gestopago;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;

import com.proyecto.servicios.entity.gestopago.GestoPagoEstadoPago;
import com.proyecto.servicios.entity.gestopago.GestoPagoPago;

public record GestoPagoPagoConsultaResponse(
        String upc,
        String numeroCuenta,
        Long idProducto,
        BigDecimal monto,
        GestoPagoEstadoPago estatus,
        boolean requiereRevisionManual,
        Instant fechaCreacion,
        Instant fechaResolucion,
        String numeroAutorizacion,
        String codigoProveedor,
        @JsonInclude(JsonInclude.Include.NON_NULL) String ultimosDigitos,
        @JsonInclude(JsonInclude.Include.NON_NULL) String mensajeProveedor,
        @JsonInclude(JsonInclude.Include.NON_NULL) String detalleComunicacion,
        @JsonInclude(JsonInclude.Include.NON_NULL) Integer codigoHttpProveedor,
        @JsonInclude(JsonInclude.Include.NON_NULL) String leyendaProducto,
        @JsonInclude(JsonInclude.Include.NON_NULL) String idTransaccionProveedor) {

    public GestoPagoPagoConsultaResponse(String upc, String numeroCuenta, Long idProducto,
            BigDecimal monto, GestoPagoEstadoPago estatus, boolean requiereRevisionManual,
            Instant fechaCreacion, Instant fechaResolucion, String numeroAutorizacion,
            String codigoProveedor, String ultimosDigitos) {
        this(upc, numeroCuenta, idProducto, monto, estatus, requiereRevisionManual,
                fechaCreacion, fechaResolucion, numeroAutorizacion, codigoProveedor,
                ultimosDigitos, null, null, null, null, null);
    }

    public GestoPagoPagoConsultaResponse(String upc, String numeroCuenta, Long idProducto,
            BigDecimal monto, GestoPagoEstadoPago estatus, boolean requiereRevisionManual,
            Instant fechaCreacion, Instant fechaResolucion, String numeroAutorizacion,
            String codigoProveedor, String ultimosDigitos, String mensajeProveedor,
            String detalleComunicacion, Integer codigoHttpProveedor) {
        this(upc, numeroCuenta, idProducto, monto, estatus, requiereRevisionManual,
                fechaCreacion, fechaResolucion, numeroAutorizacion, codigoProveedor,
                ultimosDigitos, mensajeProveedor, detalleComunicacion, codigoHttpProveedor, null, null);
    }

    public GestoPagoPagoConsultaResponse sinNumeroCuenta() {
        if (numeroCuenta == null) {
            return this;
        }
        String terminacion = numeroCuenta.matches("[0-9]{20}")
                ? numeroCuenta.substring(numeroCuenta.length() - 4) : null;
        return new GestoPagoPagoConsultaResponse(upc, null, idProducto, monto, estatus,
                requiereRevisionManual, fechaCreacion, fechaResolucion, numeroAutorizacion, codigoProveedor, terminacion,
                mensajeProveedor, detalleComunicacion, codigoHttpProveedor, leyendaProducto, idTransaccionProveedor);
    }

    public static GestoPagoPagoConsultaResponse desde(GestoPagoPago pago) {
        return new GestoPagoPagoConsultaResponse(
                pago.getUpc(),
                pago.getCuenta().getNumeroCuenta(),
                pago.getIdProductoProveedor(),
                pago.getMontoPago(),
                pago.getEstatus(),
                pago.getEstatus() == GestoPagoEstadoPago.PENDIENTE
                        && pago.getFechaEnvio() != null
                        && pago.getFechaEnvio().isBefore(Instant.now().minus(Duration.ofHours(24))),
                pago.getFechaCreacion(),
                pago.getFechaResolucion(),
                pago.getEstatus() == GestoPagoEstadoPago.EXITOSO
                        ? pago.getNumeroAutorizacion() : null,
                pago.getCodigoProveedor(),
                null,
                pago.getEstatus() == GestoPagoEstadoPago.EXITOSO ? null : pago.getMensajeProveedor(),
                pago.getEstatus() == GestoPagoEstadoPago.EXITOSO ? null : pago.getDetalleComunicacion(),
                pago.getEstatus() == GestoPagoEstadoPago.EXITOSO ? null : pago.getCodigoHttpProveedor(),
                pago.getLeyendaProducto(),
                pago.getIdTransaccionProveedor());
    }
}
