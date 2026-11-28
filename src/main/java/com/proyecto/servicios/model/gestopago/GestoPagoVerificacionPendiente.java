package com.proyecto.servicios.model.gestopago;

import java.time.Instant;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GestoPagoVerificacionPendiente(
        UUID idVerificacion,
        Instant expiraEn,
        Instant reenviarDesde,
        String metodo,
        boolean requiereVinculacion,
        String claveConfiguracion,
        String uriConfiguracion) {
    public GestoPagoVerificacionPendiente(UUID idVerificacion, Instant expiraEn, Instant reenviarDesde) {
        this(idVerificacion, expiraEn, reenviarDesde, "CORREO", false, null, null);
    }

    @Override
    public String toString() {
        return "GestoPagoVerificacionPendiente[metodo=" + metodo + ", requiereVinculacion=" + requiereVinculacion + "]";
    }
}
