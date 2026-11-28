package com.proyecto.servicios.service;

import java.util.UUID;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoPlataforma;
import com.proyecto.servicios.model.gestopago.GestoPagoVerificacionPendiente;
import com.proyecto.servicios.security.GestoPagoPrincipal;

public interface GestoPagoAuthService {
    GestoPagoVerificacionPendiente iniciarSesion(GestoPagoLoginRequest request);

    GestoPagoVerificacionPendiente iniciarSesionTotp(GestoPagoLoginRequest request);

    GestoPagoLoginResponse verificarCodigo(UUID idVerificacion, String codigo);

    GestoPagoLoginResponse verificarCodigo(UUID idVerificacion, String codigo, GestoPagoPlataforma plataforma);

    GestoPagoVerificacionPendiente reenviarCodigo(UUID idVerificacion);

    GestoPagoPrincipal obtenerPrincipalActivo(Integer usuarioId);
}
