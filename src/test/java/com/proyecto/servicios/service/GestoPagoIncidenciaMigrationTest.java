package com.proyecto.servicios.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.util.Objects;

import org.junit.jupiter.api.Test;

class GestoPagoIncidenciaMigrationTest {
    @Test
    void conservaPagosExistentesYGuardaMensajesCompletos() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:h2:mem:incidencia;MODE=PostgreSQL");
                var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE gestopago_pagos (id BIGINT PRIMARY KEY, mensaje_proveedor VARCHAR(500))");
            statement.execute("INSERT INTO gestopago_pagos (id, mensaje_proveedor) VALUES (1, 'Motivo anterior')");
            try (var stream = Objects.requireNonNull(getClass().getResourceAsStream(
                    "/db/migration/V18__add_gestopago_pago_incidencia.sql"))) {
                String migration = new String(stream.readAllBytes(), StandardCharsets.UTF_8)
                        .replaceAll(",\\s*(?=ADD COLUMN)", "; ALTER TABLE gestopago_pagos ");
                for (String sql : migration.split(";")) {
                    if (!sql.isBlank()) statement.execute(sql);
                }
            }
            String mensaje = "Mensaje completo del proveedor. ".repeat(200);
            try (var insert = connection.prepareStatement("INSERT INTO gestopago_pagos "
                    + "(id, mensaje_proveedor, detalle_comunicacion, codigo_http_proveedor) VALUES (2, ?, ?, ?)")) {
                insert.setString(1, mensaje);
                insert.setString(2, "Respuesta HTTP 403");
                insert.setInt(3, 403);
                assertEquals(1, insert.executeUpdate());
            }
            try (var rows = statement.executeQuery("SELECT * FROM gestopago_pagos ORDER BY id")) {
                assertTrue(rows.next());
                assertEquals("Motivo anterior", rows.getString("mensaje_proveedor"));
                assertTrue(rows.next());
                assertEquals(mensaje, rows.getString("mensaje_proveedor"));
                assertEquals("Respuesta HTTP 403", rows.getString("detalle_comunicacion"));
                assertEquals(403, rows.getInt("codigo_http_proveedor"));
            }
        }
    }
}
