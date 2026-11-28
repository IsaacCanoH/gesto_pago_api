package com.proyecto.servicios.model.gestopago;

import java.math.BigDecimal;

public record GestoPagoReservaPagoCommand(
        String numeroCuenta,
        Long idServicio,
        Long idProducto,
        Integer tipoFront,
        BigDecimal montoPago,
        String telefono,
        String referencia,
        Integer idCuenta) {

    public GestoPagoReservaPagoCommand(String numeroCuenta, Long idServicio, Long idProducto, Integer tipoFront,
            BigDecimal montoPago, String telefono, String referencia) {
        this(numeroCuenta, idServicio, idProducto, tipoFront, montoPago, telefono, referencia, null);
    }

    public boolean tieneCuentaValida() {
        return idCuenta == null
                ? numeroCuenta != null && !numeroCuenta.isBlank()
                : idCuenta > 0 && numeroCuenta == null;
    }

}
