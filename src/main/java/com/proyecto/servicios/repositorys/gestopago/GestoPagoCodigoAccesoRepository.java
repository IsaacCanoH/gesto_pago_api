package com.proyecto.servicios.repositorys.gestopago;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.proyecto.servicios.entity.gestopago.GestoPagoCodigoAcceso;

public interface GestoPagoCodigoAccesoRepository extends JpaRepository<GestoPagoCodigoAcceso, Integer> {
    @Query("select c.usuarioId from GestoPagoCodigoAcceso c where c.idVerificacion = :id")
    Optional<Integer> buscarUsuarioPorVerificacion(@Param("id") UUID id);
}
