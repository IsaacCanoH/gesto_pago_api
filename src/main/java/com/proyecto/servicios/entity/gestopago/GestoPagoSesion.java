package com.proyecto.servicios.entity.gestopago;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "gestopago_sesiones")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GestoPagoSesion {
    @Id
    private UUID id;

    @Column(name = "usuario_id", nullable = false)
    private Integer usuarioId;

    @Column(name = "expira_en", nullable = false)
    private Instant expiraEn;

    @Column(nullable = false)
    private boolean revocada;

    public GestoPagoSesion(Integer usuarioId, Instant expiraEn) {
        this.id = UUID.randomUUID();
        this.usuarioId = usuarioId;
        this.expiraEn = expiraEn;
    }

    public boolean estaVigente(Instant ahora) {
        return !revocada && expiraEn.isAfter(ahora);
    }

    public void revocar() {
        revocada = true;
    }
}
