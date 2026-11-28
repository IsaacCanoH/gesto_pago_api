package com.proyecto.servicios.exception;



public class GestoPagoSesionSustituidaException extends GestoPagoCredencialesInvalidasException {
    public GestoPagoSesionSustituidaException() {
        super("Tu sesión se cerró porque continuaste en otro dispositivo.");
    }
}
