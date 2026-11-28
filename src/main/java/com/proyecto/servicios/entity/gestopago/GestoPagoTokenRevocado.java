package com.proyecto.servicios.entity.gestopago;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "gestopago_tokens_revocados")
@Getter
@NoArgsConstructor
public class GestoPagoTokenRevocado {
    @Id
    @Column(name = "id_token", length = 80, nullable = false)
    private String idToken;

    @Column(name = "expira_en", nullable = false)
    private Instant expiraEn;
}
