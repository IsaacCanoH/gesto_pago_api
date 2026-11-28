package com.proyecto.servicios.repositorys.gestopago;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.proyecto.servicios.entity.gestopago.GestoPagoAutenticadorTotp;

public interface GestoPagoAutenticadorTotpRepository extends JpaRepository<GestoPagoAutenticadorTotp, Integer> {
    boolean existsByIdVerificacion(UUID id);

    @Query("select a.usuarioId from GestoPagoAutenticadorTotp a where a.idVerificacion = :id")
    Optional<Integer> buscarUsuarioPorVerificacion(@Param("id") UUID id);
}
