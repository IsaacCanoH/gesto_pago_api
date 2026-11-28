package com.proyecto.servicios.model.gestopago;

import java.time.Instant;

public record GestoPagoConflictoSesion(String confirmacion, Instant expiraEn, GestoPagoPlataforma plataformaActiva) {
    @Override
    public String toString() {
        return "GestoPagoConflictoSesion";
    }
}
