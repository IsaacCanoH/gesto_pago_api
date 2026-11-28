package com.proyecto.servicios.exception;

import lombok.Getter;

@Getter
public class GestoPagoVerificacionException extends RuntimeException {
    public enum Motivo {
        CODIGO_INVALIDO,
        LIMITE,
        CORREO_NO_DISPONIBLE
    }

    private final Motivo motivo;

    private GestoPagoVerificacionException(Motivo motivo, String mensaje) {
        super(mensaje);
        this.motivo = motivo;
    }

    public static GestoPagoVerificacionException codigoInvalido() {
        return new GestoPagoVerificacionException(Motivo.CODIGO_INVALIDO,
                "El código es incorrecto o la verificación ya no está activa");
    }

    public static GestoPagoVerificacionException limite() {
        return new GestoPagoVerificacionException(Motivo.LIMITE,
                "Espera antes de solicitar otro código o volver a intentar");
    }

    public static GestoPagoVerificacionException correoNoDisponible() {
        return new GestoPagoVerificacionException(Motivo.CORREO_NO_DISPONIBLE,
                "No fue posible enviar el código de verificación");
    }
}
