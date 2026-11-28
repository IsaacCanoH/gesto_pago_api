package com.proyecto.servicios.entity.gestopago;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "gestopago_refresh_tokens")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GestoPagoRefreshToken {
    @Id
    @Column(length = 64)
    private String huella;

    @Column(name = "sesion_id", nullable = false)
    private UUID sesionId;

    @Column(nullable = false)
    private boolean consumido;

    public GestoPagoRefreshToken(String huella, UUID sesionId) {
        this.huella = huella;
        this.sesionId = sesionId;
    }

    public void consumir() {
        consumido = true;
    }
}
