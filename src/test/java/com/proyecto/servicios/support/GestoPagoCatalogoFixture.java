package com.proyecto.servicios.support;

import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

public final class GestoPagoCatalogoFixture {
    private GestoPagoCatalogoFixture() {}

    public static DataSource crear() {
        var datasource = new DriverManagerDataSource("jdbc:h2:mem:catalogos-" + UUID.randomUUID()
                + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
        new ResourceDatabasePopulator(new ClassPathResource(
                "db/migration/V25__create_gestopago_catalogos_registro.sql")).execute(datasource);
        return datasource;
    }
}
