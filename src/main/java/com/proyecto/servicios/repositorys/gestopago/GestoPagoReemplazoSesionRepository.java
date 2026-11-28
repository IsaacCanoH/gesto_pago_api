package com.proyecto.servicios.repositorys.gestopago;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.proyecto.servicios.entity.gestopago.GestoPagoReemplazoSesion;

public interface GestoPagoReemplazoSesionRepository extends JpaRepository<GestoPagoReemplazoSesion, Integer> {
    @Query(
            "select r.usuarioId from GestoPagoReemplazoSesion r where r.huella = :huella")
    Optional<Integer> buscarUsuarioPorHuella(@Param("huella") String huella);
}
