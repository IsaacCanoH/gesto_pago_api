package com.proyecto.servicios.service;

import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;

public interface GestoPagoSesionService {
    GestoPagoLoginResponse abrir(Integer usuarioId);

    GestoPagoLoginResponse renovar(String refreshToken);

    Integer validar(String token);

    void cerrar(String token);
}
