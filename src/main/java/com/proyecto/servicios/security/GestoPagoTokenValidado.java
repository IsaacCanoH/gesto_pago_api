package com.proyecto.servicios.security;

import java.time.Instant;
import java.util.UUID;

public record GestoPagoTokenValidado(Integer usuarioId, String id, Instant expiraEn, UUID sesionId) {
}
