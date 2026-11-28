package com.proyecto.servicios.repositorys.gestopago;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.proyecto.servicios.entity.gestopago.GestoPagoRefreshToken;

public interface GestoPagoRefreshTokenRepository extends JpaRepository<GestoPagoRefreshToken, String> {
    @Query("select r.sesionId from GestoPagoRefreshToken r where r.huella = :huella")
    Optional<UUID> buscarSesion(@Param("huella") String huella);
}
