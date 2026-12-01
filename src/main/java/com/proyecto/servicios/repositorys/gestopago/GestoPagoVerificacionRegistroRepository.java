package com.proyecto.servicios.repositorys.gestopago;

import com.proyecto.servicios.entity.gestopago.GestoPagoVerificacionRegistro;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface GestoPagoVerificacionRegistroRepository extends JpaRepository<GestoPagoVerificacionRegistro, String> {
    @Modifying
    @Query(value = """
            INSERT INTO gestopago_verificaciones_registro (correo, id_verificacion, enviado_en, expira_en)
            VALUES (:correo, :id, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP)
            ON CONFLICT (correo) DO NOTHING
            """, nativeQuery = true)
    void asegurar(@Param("correo") String correo, @Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from GestoPagoVerificacionRegistro v where v.correo = :correo")
    Optional<GestoPagoVerificacionRegistro> bloquear(@Param("correo") String correo);

    @Query("select v.correo from GestoPagoVerificacionRegistro v where v.idVerificacion = :id")
    Optional<String> buscarCorreo(@Param("id") UUID id);
}
