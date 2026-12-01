package com.proyecto.servicios.model.gestopago;

import java.time.Instant;
import java.util.UUID;

public record GestoPagoRegistroCorreoResponse(UUID idVerificacion, Instant expiraEn, Instant reenviarEn) {}
