package com.proyecto.servicios.exception;

import com.proyecto.servicios.model.gestopago.GestoPagoConflictoSesion;

public class GestoPagoSesionActivaException extends RuntimeException {
    private final GestoPagoConflictoSesion conflicto;

    public GestoPagoSesionActivaException(GestoPagoConflictoSesion conflicto) {
        super("Ya tienes una sesión activa. Confirma si deseas continuar en este dispositivo.");
        this.conflicto = conflicto;
    }

    public GestoPagoConflictoSesion getConflicto() {
        return conflicto;
    }
}
