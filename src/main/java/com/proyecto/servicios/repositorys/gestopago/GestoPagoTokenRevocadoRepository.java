package com.proyecto.servicios.repositorys.gestopago;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.proyecto.servicios.entity.gestopago.GestoPagoTokenRevocado;

public interface GestoPagoTokenRevocadoRepository extends JpaRepository<GestoPagoTokenRevocado, String> {
    @Modifying
    @Query(value = """
            insert into gestopago_tokens_revocados (id_token, expira_en)
            values (:id, :expiraEn)
            on conflict (id_token) do nothing
            """, nativeQuery = true)
    void revocar(@Param("id") String id, @Param("expiraEn") Instant expiraEn);

    @Modifying
    @Query("delete from GestoPagoTokenRevocado token where token.expiraEn <= :ahora")
    void eliminarExpirados(@Param("ahora") Instant ahora);
}
