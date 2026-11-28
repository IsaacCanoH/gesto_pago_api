package com.proyecto.servicios.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class GestoPagoLimiteSolicitudes {
    private final JdbcTemplate db;

    public GestoPagoLimiteSolicitudes(@Qualifier("sfDatasource") DataSource dataSource) {
        db = new JdbcTemplate(dataSource);
    }

    public record Resultado(boolean permitido, long reintentarEn, boolean primerBloqueo) {
    }

    public Resultado consumir(String operacion, String sujeto, int limite, int segundos) {
        String clave = huella(operacion + ":" + sujeto);
        return db.queryForObject("""
                INSERT INTO gestopago_limites_solicitudes AS limite (clave, solicitudes, expira_en)
                VALUES (?, 1, clock_timestamp() + (? * INTERVAL '1 second'))
                ON CONFLICT (clave) DO UPDATE SET
                    solicitudes = CASE WHEN limite.expira_en <= clock_timestamp()
                        THEN 1 ELSE limite.solicitudes + 1 END,
                    expira_en = CASE WHEN limite.expira_en <= clock_timestamp()
                        THEN EXCLUDED.expira_en ELSE limite.expira_en END
                RETURNING solicitudes, GREATEST(1, CEIL(EXTRACT(EPOCH FROM (expira_en - clock_timestamp())))) AS espera
                """, (rs, fila) -> new Resultado(rs.getLong("solicitudes") <= limite,
                        rs.getLong("espera"), rs.getLong("solicitudes") == limite + 1), clave, segundos);
    }

    @Scheduled(fixedDelay = 3600000, initialDelay = 3600000)
    public void limpiarExpirados() {
        db.update("DELETE FROM gestopago_limites_solicitudes WHERE expira_en < clock_timestamp() - INTERVAL '1 hour'");
    }

    public static String huella(String valor) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(valor.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 no está disponible", exception);
        }
    }
}
