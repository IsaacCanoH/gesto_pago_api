package com.proyecto.servicios.exception;



public class GestoPagoCredencialesInvalidasException extends RuntimeException {
    public GestoPagoCredencialesInvalidasException() {
        this("Credenciales inválidas");
    }

    protected GestoPagoCredencialesInvalidasException(String mensaje) {
        super(mensaje);
    }
}
