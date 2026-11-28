package com.proyecto.servicios.exception;

public class GestoPagoLimiteSolicitudesException extends RuntimeException {
    private final long reintentarEn;

    public GestoPagoLimiteSolicitudesException(long reintentarEn) {
        super("Demasiados intentos. Espera antes de intentar de nuevo");
        this.reintentarEn = reintentarEn;
    }

    public long getReintentarEn() {
        return reintentarEn;
    }
}
