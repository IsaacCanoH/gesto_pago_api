package com.proyecto.servicios.service;

import java.util.UUID;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoPlataforma;
import com.proyecto.servicios.model.gestopago.GestoPagoVerificacionPendiente;

public interface GestoPagoTotpService {
    boolean estaActivado(Integer usuarioId);
    boolean tieneVerificacion(UUID id);
    GestoPagoVerificacionPendiente iniciar(Integer usuarioId);
    GestoPagoLoginResponse verificar(UUID id, String codigo);

    GestoPagoLoginResponse verificar(UUID id, String codigo, GestoPagoPlataforma plataforma);
}
