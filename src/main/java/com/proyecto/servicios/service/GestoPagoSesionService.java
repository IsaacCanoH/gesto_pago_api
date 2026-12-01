package com.proyecto.servicios.service;

import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoPlataforma;

public interface GestoPagoSesionService {
    GestoPagoLoginResponse abrir(Integer usuarioId);

    GestoPagoLoginResponse abrir(Integer usuarioId, GestoPagoPlataforma plataforma);

    GestoPagoLoginResponse abrir(Integer usuarioId, GestoPagoPlataforma plataforma, String pinComprasHash);

    GestoPagoLoginResponse reemplazar(String confirmacion);

    void cancelarReemplazo(String confirmacion);

    GestoPagoLoginResponse renovar(String refreshToken);

    Integer validar(String token);

    void cerrar(String token);
}
