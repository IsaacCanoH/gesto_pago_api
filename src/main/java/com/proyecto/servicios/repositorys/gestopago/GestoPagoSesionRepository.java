package com.proyecto.servicios.repositorys.gestopago;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.proyecto.servicios.entity.gestopago.GestoPagoSesion;

public interface GestoPagoSesionRepository extends JpaRepository<GestoPagoSesion, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from GestoPagoSesion s where s.id = :id")
    Optional<GestoPagoSesion> findByIdParaActualizar(@Param("id") UUID id);

    @Query("select s from GestoPagoSesion s where s.usuarioId = :usuarioId and s.revocada = false")
    List<GestoPagoSesion> buscarNoRevocadas(@Param("usuarioId") Integer usuarioId);

    @Modifying
    @Query("delete from GestoPagoSesion s where s.expiraEn <= :ahora")
    void eliminarExpiradas(@Param("ahora") Instant ahora);
}
