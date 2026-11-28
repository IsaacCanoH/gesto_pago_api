package com.proyecto.servicios.model.gestopago;

import java.math.BigDecimal;

public record GestoPagoCuentaGestionResponse(
        Integer idCuenta,
        String ultimosDigitos,
        BigDecimal saldo,
        String estatus) {
}
