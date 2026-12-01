package com.proyecto.servicios.repositorys.correos;

import static org.junit.jupiter.api.Assertions.*;
import com.proyecto.servicios.model.gestopago.GestoPagoComprobanteCorreo;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.support.TransactionTemplate;

@EnabledIfEnvironmentVariable(named = "GESTOPAGO_TEST_DB_URL", matches = ".+")
class GestoPagoComprobanteRepositoryIntegrationTest {
    private DriverManagerDataSource datasource;
    private JdbcTemplate jdbc;
    private GestoPagoComprobanteRepository repository;
    private String schema;
    private final GestoPagoComprobanteCorreo correo = new GestoPagoComprobanteCorreo(
            "cliente@gmail.com", "Comprobante", "<p>Pago</p>", "Pago");

    @BeforeEach
    void preparar() {
        datasource = new DriverManagerDataSource(System.getenv("GESTOPAGO_TEST_DB_URL"),
                System.getenv("GESTOPAGO_TEST_DB_USER"), System.getenv("GESTOPAGO_TEST_DB_PASSWORD"));
        schema = "prueba_correo_" + UUID.randomUUID().toString().replace("-", "");
        new JdbcTemplate(datasource).execute("CREATE SCHEMA " + schema);
        var properties = new java.util.Properties(); properties.setProperty("currentSchema", schema);
        datasource.setConnectionProperties(properties);
        jdbc = new JdbcTemplate(datasource);
        jdbc.execute("CREATE TABLE gestopago_pagos (id BIGINT PRIMARY KEY)");
        new ResourceDatabasePopulator(new ClassPathResource(
                "db/migration/V22__create_gestopago_comprobantes_correo.sql")).execute(datasource);
        jdbc.update("INSERT INTO gestopago_pagos (id) VALUES (1), (2)");
        repository = new GestoPagoComprobanteRepository(datasource);
    }

    @AfterEach
    void cerrar() {
        if (jdbc != null) jdbc.execute("DROP SCHEMA " + schema + " CASCADE");
    }

    @Test
    void laColaEsTransaccionalYNoRepiteElMismoPago() {
        var transaction = new TransactionTemplate(new DataSourceTransactionManager(datasource));
        assertThrows(IllegalStateException.class, () -> transaction.execute(status -> {
            repository.encolar(1, correo); throw new IllegalStateException("rollback");
        }));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM gestopago_comprobantes_correo", Integer.class));
        repository.encolar(1, correo); repository.encolar(1, correo);
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM gestopago_comprobantes_correo", Integer.class));
        var pendiente = repository.reclamar().orElseThrow();
        assertTrue(repository.reclamar().isEmpty());
        repository.enviado(pendiente, "id-mensaje");
        assertTrue(repository.reclamar().isEmpty());
        assertEquals("id-mensaje", jdbc.queryForObject("SELECT id_mensaje FROM gestopago_comprobantes_correo", String.class));
    }

    @Test
    void soloUnTrabajadorPuedeReclamarUnComprobante() throws Exception {
        repository.encolar(1, correo);
        var executor = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> reclamar = () -> repository.reclamar().isPresent();
            var tareas = executor.invokeAll(List.of(reclamar, reclamar));
            int reclamados = 0;
            for (var tarea : tareas) if (tarea.get(10, TimeUnit.SECONDS)) reclamados++;
            assertEquals(1, reclamados);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void recuperaUnBloqueoVencidoYRechazaLasMarcasDeUnTrabajadorAnterior() {
        repository.encolar(1, correo);
        var primero = repository.reclamar().orElseThrow();
        jdbc.update("UPDATE gestopago_comprobantes_correo SET bloqueo_hasta = CURRENT_TIMESTAMP - INTERVAL '1 second'");
        var segundo = repository.reclamar().orElseThrow();
        assertEquals(primero.claveIdempotencia(), segundo.claveIdempotencia());
        assertNotEquals(primero.token(), segundo.token());
        repository.enviado(primero, "id-anterior");
        assertNull(jdbc.queryForObject("SELECT enviado_en FROM gestopago_comprobantes_correo", java.sql.Timestamp.class));
        repository.enviado(segundo, "id-valido");
        assertTrue(repository.reclamar().isEmpty());
    }

    @Test
    void limitaIntentosYDetieneErroresDefinitivosSinPerderElContenido() {
        repository.encolar(1, correo);
        for (int intento = 1; intento <= 5; intento++) {
            var pendiente = repository.reclamar().orElseThrow();
            assertEquals(intento, pendiente.intentos());
            repository.fallido(pendiente, 503, true);
            jdbc.update("UPDATE gestopago_comprobantes_correo SET proximo_intento = CURRENT_TIMESTAMP");
        }
        assertTrue(repository.reclamar().isEmpty());
        repository.encolar(2, correo);
        var pendiente = repository.reclamar().orElseThrow();
        repository.fallido(pendiente, 401, false);
        jdbc.update("UPDATE gestopago_comprobantes_correo SET proximo_intento = CURRENT_TIMESTAMP");
        assertTrue(repository.reclamar().isEmpty());
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM gestopago_comprobantes_correo", Integer.class));
    }

    @Test
    void noReenviaAutomaticamenteUnIntentoAntiguoConResultadoIncierto() {
        repository.encolar(1, correo); repository.reclamar().orElseThrow();
        jdbc.update("UPDATE gestopago_comprobantes_correo SET primer_intento = CURRENT_TIMESTAMP - INTERVAL '1 hour', bloqueo_hasta = NULL");
        assertTrue(repository.reclamar().isEmpty());
    }
}
