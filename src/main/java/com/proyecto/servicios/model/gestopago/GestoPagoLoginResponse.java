package com.proyecto.servicios.model.gestopago;

import java.time.Instant;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GestoPagoLoginResponse(String token, Instant expiraEn, String refreshToken, Instant refreshExpiraEn) {
    public GestoPagoLoginResponse(String token, Instant expiraEn) {
        this(token, expiraEn, null, null);
    }

    @com.fasterxml.jackson.annotation.JsonProperty("renovacionPorCookie")
    public boolean renovacionPorCookie() {
        return refreshToken == null && refreshExpiraEn != null;
    }

    @Override
    public String toString() {
        return "GestoPagoLoginResponse";
    }
}
