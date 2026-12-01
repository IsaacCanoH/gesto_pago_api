package com.proyecto.servicios.entity.gestopago;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import com.proyecto.servicios.model.gestopago.GestoPagoPlataforma;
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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private GestoPagoPlataforma plataforma = GestoPagoPlataforma.DESCONOCIDA;

    @Column(nullable = false)
    private boolean sustituida;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "pin_compras_hash", length = 255)
    private String pinComprasHash;

    public void establecerPinCompras(String hash) {
        pinComprasHash = hash;
    }

    public GestoPagoSesion(Integer usuarioId, Instant expiraEn) {
        this(usuarioId, expiraEn, GestoPagoPlataforma.DESCONOCIDA);
    }

    public GestoPagoSesion(Integer usuarioId, Instant expiraEn, GestoPagoPlataforma plataforma) {
        this.id = UUID.randomUUID();
        this.usuarioId = usuarioId;
        this.expiraEn = expiraEn;
        this.plataforma = plataforma;
    }

    public boolean estaVigente(Instant ahora) {
        return !revocada && expiraEn.isAfter(ahora);
    }

    public void sustituir() {
        revocada = true;
        pinComprasHash = null;
        sustituida = true;
    }

    public void revocar() {
        revocada = true;
        pinComprasHash = null;
    }
}
