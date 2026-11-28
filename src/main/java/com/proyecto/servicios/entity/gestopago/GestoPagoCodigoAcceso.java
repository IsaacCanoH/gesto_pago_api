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
@Table(name = "gestopago_codigos_acceso")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GestoPagoCodigoAcceso {
    @Id
    @Column(name = "usuario_id")
    private Integer usuarioId;

    @Column(name = "id_verificacion", nullable = false)
    private UUID idVerificacion;

    @Column(length = 64)
    private String huella;

    @Column(name = "expira_en", nullable = false)
    private Instant expiraEn;

    @Column(name = "reenviar_desde", nullable = false)
    private Instant reenviarDesde;

    @Column(name = "intentos_restantes", nullable = false)
    private int intentosRestantes;

    public GestoPagoCodigoAcceso(Integer usuarioId, Instant expiraEn, int intentosRestantes) {
        this.usuarioId = usuarioId;
        this.expiraEn = expiraEn;
        this.intentosRestantes = intentosRestantes;
    }

    public void renovar(UUID idVerificacion, String huella, Instant reenviarDesde) {
        this.idVerificacion = idVerificacion;
        this.huella = huella;
        this.reenviarDesde = reenviarDesde;
    }

    public boolean sigueVigente(Instant ahora) {
        return huella != null && expiraEn.isAfter(ahora);
    }

    public void registrarFallo() {
        intentosRestantes--;
    }

    public void consumir() {
        huella = null;
    }
}
