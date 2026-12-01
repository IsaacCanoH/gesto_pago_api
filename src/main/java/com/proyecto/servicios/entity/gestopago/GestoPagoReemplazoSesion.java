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
@Table(name = "gestopago_reemplazos_sesion")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GestoPagoReemplazoSesion {
    @Id
    @Column(name = "usuario_id")
    private Integer usuarioId;
    @Column(nullable = false, unique = true, length = 64)
    private String huella;
    @Column(name = "sesion_anterior", nullable = false)
    private UUID sesionAnterior;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private GestoPagoPlataforma plataforma;
    @Column(name = "expira_en", nullable = false)
    private Instant expiraEn;
    @Column(nullable = false)
    private boolean consumido;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "pin_compras_hash", length = 255)
    private String pinComprasHash;

    public void establecerPinCompras(String hash) {
        pinComprasHash = hash;
    }

    public GestoPagoReemplazoSesion(Integer usuarioId, String huella, UUID sesionAnterior,
            GestoPagoPlataforma plataforma, Instant expiraEn) {
        this.usuarioId = usuarioId;
        this.huella = huella;
        this.sesionAnterior = sesionAnterior;
        this.plataforma = plataforma;
        this.expiraEn = expiraEn;
    }

    public boolean estaVigente(Instant ahora) {
        return !consumido && expiraEn.isAfter(ahora);
    }

    public void consumir() {
        consumido = true;
        pinComprasHash = null;
    }
}
