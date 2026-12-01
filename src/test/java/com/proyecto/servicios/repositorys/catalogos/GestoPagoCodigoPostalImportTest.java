package com.proyecto.servicios.repositorys.catalogos;

import static org.junit.jupiter.api.Assertions.*;

import com.proyecto.servicios.entity.gestopago.GestoPagoCodigoPostal;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoCodigoPostalRepository;
import com.proyecto.servicios.service.Impl.GestoPagoCodigoPostalServiceImpl;
import org.h2.jdbcx.JdbcDataSource;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

class GestoPagoCodigoPostalImportTest {
    @Test
    void cargaElArchivoCompletoYConsultaMedianteJpa() {
        var datasource = new JdbcDataSource();
        String url = "jdbc:h2:mem:catalogo_postal;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        datasource.setURL(url);
        new ResourceDatabasePopulator(new ClassPathResource(
                "db/migration/V21__create_gestopago_codigos_postales.sql")).execute(datasource);
        var jdbc = new JdbcTemplate(datasource);
        assertEquals(158570L, jdbc.queryForObject("select count(*) from gestopago_codigos_postales", Long.class));
        assertEquals(31856L, jdbc.queryForObject("select count(distinct codigo_postal) from gestopago_codigos_postales", Long.class));
        assertEquals(32L, jdbc.queryForObject("select count(distinct estado) from gestopago_codigos_postales", Long.class));
        var configuration = new Configuration().addAnnotatedClass(GestoPagoCodigoPostal.class);
        configuration.setProperty("hibernate.connection.url", url);
        configuration.setProperty("hibernate.hbm2ddl.auto", "none");
        try (var factory = configuration.buildSessionFactory(); var manager = factory.createEntityManager()) {
            var repository = new JpaRepositoryFactory(manager).getRepository(GestoPagoCodigoPostalRepository.class);
            var service = new GestoPagoCodigoPostalServiceImpl(repository);
            assertEquals("Roma Norte", service.consultar("06700").colonias().get(0).nombre());
            assertEquals("San Ángel", service.consultar("01000").colonias().get(0).nombre());
            assertEquals("Guanajuato", service.consultar("37800").estado());
            String varios = jdbc.queryForObject("select codigo_postal from gestopago_codigos_postales group by codigo_postal having count(*) > 1 limit 1", String.class);
            assertTrue(service.consultar(varios).colonias().size() > 1);
        }
    }
}
