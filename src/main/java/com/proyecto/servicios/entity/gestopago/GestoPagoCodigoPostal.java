package com.proyecto.servicios.entity.gestopago;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "gestopago_codigos_postales")
@Getter
@NoArgsConstructor
public class GestoPagoCodigoPostal {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "codigo_postal", nullable = false, length = 5)
    private String codigoPostal;
    @Column(nullable = false, length = 100)
    private String estado;
    @Column(nullable = false, length = 100)
    private String municipio;
    @Column(nullable = false, length = 100)
    private String colonia;
}
