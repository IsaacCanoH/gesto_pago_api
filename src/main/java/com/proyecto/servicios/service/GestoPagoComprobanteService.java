package com.proyecto.servicios.service;

import com.proyecto.servicios.entity.gestopago.GestoPagoEstadoPago;
import com.proyecto.servicios.entity.gestopago.GestoPagoPago;
import com.proyecto.servicios.repositorys.correos.GestoPagoComprobanteRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoUsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GestoPagoComprobanteService {
    private final GestoPagoUsuarioRepository usuarios;
    private final GestoPagoComprobanteRepository comprobantes;
    private final GestoPagoComprobanteRenderer renderer;

    @Transactional(transactionManager = "sfTransactionManager", propagation = Propagation.MANDATORY)
    public void encolar(GestoPagoPago pago) {
        if (pago.getEstatus() != GestoPagoEstadoPago.EXITOSO && pago.getEstatus() != GestoPagoEstadoPago.FALLIDO) return;
        var usuario = usuarios.findByCliente_Id(pago.getCuenta().getCliente().getId())
                .orElseThrow(() -> new IllegalStateException("El pago no tiene un usuario asociado"));
        comprobantes.encolar(pago.getId(), renderer.crear(pago, usuario));
    }
}
