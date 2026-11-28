package com.proyecto.servicios.entity.gestopago;

import java.time.Duration;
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
@Table(name = "gestopago_autenticadores_totp")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GestoPagoAutenticadorTotp {
    @Id
    @Column(name = "usuario_id")
    private Integer usuarioId;
    @Column(name = "secreto_cifrado", nullable = false)
    private String secretoCifrado;
    @Column(nullable = false)
    private boolean activado;
    @Column(name = "ultimo_paso", nullable = false)
    private long ultimoPaso = -1;
    @Column(name = "intentos_fallidos", nullable = false)
    private int intentosFallidos;
    @Column(name = "bloqueado_hasta")
    private Instant bloqueadoHasta;
    @Column(name = "id_verificacion")
    private UUID idVerificacion;
    @Column(name = "verificacion_expira_en")
    private Instant verificacionExpiraEn;
    @Column(name = "configuracion_expira_en")
    private Instant configuracionExpiraEn;

    public GestoPagoAutenticadorTotp(Integer usuarioId, String secretoCifrado, Instant configuracionExpiraEn) {
        this.usuarioId = usuarioId;
        this.secretoCifrado = secretoCifrado;
        this.configuracionExpiraEn = configuracionExpiraEn;
    }

    public void renovarConfiguracion(String secretoCifrado, Instant expiraEn) {
        if (activado) throw new IllegalStateException("El autenticador ya está vinculado");
        this.secretoCifrado = secretoCifrado;
        configuracionExpiraEn = expiraEn;
    }

    public void iniciarVerificacion(UUID id, Instant expiraEn) {
        idVerificacion = id;
        verificacionExpiraEn = expiraEn;
    }

    public boolean estaBloqueado(Instant ahora) {
        if (bloqueadoHasta == null) return false;
        if (bloqueadoHasta.isAfter(ahora)) return true;
        bloqueadoHasta = null;
        intentosFallidos = 0;
        return false;
    }

    public void registrarFallo(Instant ahora) {
        intentosFallidos++;
        if (intentosFallidos >= 5) bloqueadoHasta = ahora.plus(Duration.ofMinutes(10));
    }

    public boolean verificacionVigente(UUID id, Instant ahora) {
        return id.equals(idVerificacion) && verificacionExpiraEn != null && verificacionExpiraEn.isAfter(ahora);
    }

    public void confirmar(long paso) {
        activado = true;
        ultimoPaso = paso;
        intentosFallidos = 0;
        bloqueadoHasta = null;
        idVerificacion = null;
        verificacionExpiraEn = null;
        configuracionExpiraEn = null;
    }
}
