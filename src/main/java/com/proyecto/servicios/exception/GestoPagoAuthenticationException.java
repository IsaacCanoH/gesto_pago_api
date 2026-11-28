package com.proyecto.servicios.exception;

public class GestoPagoAuthenticationException extends RuntimeException {
    private final String mensajeProveedor;

    public GestoPagoAuthenticationException(String message) {
        this(message, null, null);
    }

    public GestoPagoAuthenticationException(
            String message,
            Throwable cause) {
        this(message, null, cause);
    }

    public GestoPagoAuthenticationException(String message, String mensajeProveedor, Throwable cause) {
        super(message, cause);
        this.mensajeProveedor = mensajeProveedor == null || mensajeProveedor.isBlank()
                ? null : mensajeProveedor;
    }

    public String getMensajeProveedor() {
        return mensajeProveedor;
    }
}