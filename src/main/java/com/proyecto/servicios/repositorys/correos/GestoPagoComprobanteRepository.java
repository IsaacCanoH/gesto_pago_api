package com.proyecto.servicios.repositorys.correos;

import com.proyecto.servicios.model.gestopago.GestoPagoComprobanteCorreo;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class GestoPagoComprobanteRepository {
    private final JdbcTemplate jdbc;

    public GestoPagoComprobanteRepository(@Qualifier("sfDatasource") DataSource datasource) {
        jdbc = new JdbcTemplate(datasource);
    }

    public void encolar(long pagoId, GestoPagoComprobanteCorreo correo) {
        jdbc.update("""
                INSERT INTO gestopago_comprobantes_correo
                (pago_id, destinatario, asunto, html, texto, clave_idempotencia)
                VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT (pago_id) DO NOTHING
                """, pagoId, correo.destinatario(), correo.asunto(), correo.html(), correo.texto(), UUID.randomUUID());
    }

    public Optional<Pendiente> reclamar() {
        UUID token = UUID.randomUUID();
        var encontrados = jdbc.query("""
                UPDATE gestopago_comprobantes_correo SET bloqueo_hasta = CURRENT_TIMESTAMP + INTERVAL '2 minutes',
                    token_bloqueo = ?, intentos = intentos + 1,
                    primer_intento = COALESCE(primer_intento, CURRENT_TIMESTAMP)
                WHERE pago_id = (
                    SELECT pago_id FROM gestopago_comprobantes_correo
                    WHERE enviado_en IS NULL AND detenido = FALSE AND intentos < 5
                        AND proximo_intento <= CURRENT_TIMESTAMP
                        AND (bloqueo_hasta IS NULL OR bloqueo_hasta <= CURRENT_TIMESTAMP)
                        AND (primer_intento IS NULL OR primer_intento > CURRENT_TIMESTAMP - INTERVAL '25 minutes')
                    ORDER BY proximo_intento, pago_id LIMIT 1 FOR UPDATE SKIP LOCKED
                ) RETURNING pago_id, destinatario, asunto, html, texto, clave_idempotencia, token_bloqueo, intentos
                """, (rs, fila) -> new Pendiente(rs.getLong("pago_id"),
                        new GestoPagoComprobanteCorreo(rs.getString("destinatario"), rs.getString("asunto"),
                                rs.getString("html"), rs.getString("texto")),
                        rs.getObject("clave_idempotencia", UUID.class), rs.getObject("token_bloqueo", UUID.class),
                        rs.getInt("intentos")), token);
        return encontrados.stream().findFirst();
    }

    public void enviado(Pendiente pendiente, String mensajeId) {
        jdbc.update("""
                UPDATE gestopago_comprobantes_correo SET enviado_en = CURRENT_TIMESTAMP, id_mensaje = ?,
                    bloqueo_hasta = NULL, token_bloqueo = NULL, ultimo_codigo_error = NULL
                WHERE pago_id = ? AND token_bloqueo = ? AND enviado_en IS NULL
                """, mensajeId, pendiente.pagoId(), pendiente.token());
    }

    public void fallido(Pendiente pendiente, int codigo, boolean reintentar) {
        jdbc.update("""
                UPDATE gestopago_comprobantes_correo SET ultimo_codigo_error = ?, detenido = ?,
                    proximo_intento = CURRENT_TIMESTAMP + INTERVAL '1 minute',
                    bloqueo_hasta = NULL, token_bloqueo = NULL
                WHERE pago_id = ? AND token_bloqueo = ? AND enviado_en IS NULL
                """, codigo, !reintentar, pendiente.pagoId(), pendiente.token());
    }

    public record Pendiente(long pagoId, GestoPagoComprobanteCorreo correo,
            UUID claveIdempotencia, UUID token, int intentos) {}
}
