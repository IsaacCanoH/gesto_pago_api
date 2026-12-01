package com.proyecto.servicios.service;

import static org.junit.jupiter.api.Assertions.*;
import java.sql.DriverManager;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.junit.jupiter.api.Test;

class GestoPagoDomicilioMigrationTest {
    @Test
    void ampliaCodigoPostalSinModificarDomiciliosExistentes() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:h2:mem:domicilio;MODE=PostgreSQL"); var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE gestopago_domicilios (id INTEGER PRIMARY KEY, codigo_postal VARCHAR(5) NOT NULL)");
            statement.execute("INSERT INTO gestopago_domicilios VALUES (1, '37803')");
            try (var resource = Objects.requireNonNull(getClass().getResourceAsStream("/db/migration/V26__expand_gestopago_domicilio_codigo_postal.sql"))) {
                statement.execute(new String(resource.readAllBytes(), StandardCharsets.UTF_8));
            }
            statement.execute("INSERT INTO gestopago_domicilios VALUES (2, 'H2Y 1C6')");
            try (var rows = statement.executeQuery("SELECT codigo_postal FROM gestopago_domicilios ORDER BY id")) {
                assertTrue(rows.next());assertEquals("37803", rows.getString(1));
                assertTrue(rows.next());assertEquals("H2Y 1C6", rows.getString(1));
            }
        }
    }
}
