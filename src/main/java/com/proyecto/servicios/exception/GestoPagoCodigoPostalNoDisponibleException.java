package com.proyecto.servicios.exception;

public class GestoPagoCodigoPostalNoDisponibleException extends RuntimeException {
    public GestoPagoCodigoPostalNoDisponibleException() {
        super("No pudimos consultar el código postal. Intenta de nuevo.");
    }
}
