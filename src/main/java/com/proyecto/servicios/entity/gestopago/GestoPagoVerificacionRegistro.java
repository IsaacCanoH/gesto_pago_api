package com.proyecto.servicios.entity.gestopago;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "gestopago_verificaciones_registro")
@Getter
@Setter
public class GestoPagoVerificacionRegistro {
    @Id
    @Column(length = 100)
    private String correo;
    @Column(name = "id_verificacion", nullable = false, unique = true)
    private UUID idVerificacion;
    @Column(name = "codigo_hash", length = 255)
    private String codigoHash;
    @Column(name = "enviado_en", nullable = false)
    private Instant enviadoEn;
    @Column(name = "expira_en", nullable = false)
    private Instant expiraEn;
    @Column(name = "verificado_hasta")
    private Instant verificadoHasta;
    @Column(nullable = false)
    private int intentos;
    @Column(nullable = false)
    private boolean consumido;
}
