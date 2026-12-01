package com.proyecto.servicios.exception;

public class GestoPagoPinNoConfiguradoException extends RuntimeException {
    public GestoPagoPinNoConfiguradoException() {
        super("Inicia sesión nuevamente para habilitar tu PIN de compras");
    }
}
