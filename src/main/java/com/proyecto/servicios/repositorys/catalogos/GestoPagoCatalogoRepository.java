package com.proyecto.servicios.repositorys.catalogos;

import java.util.List;
import javax.sql.DataSource;
import com.proyecto.servicios.model.catalogos.CatalogoNacionalidad;
import com.proyecto.servicios.model.catalogos.CatalogoOpcion;
import com.proyecto.servicios.model.catalogos.CatalogoPais;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class GestoPagoCatalogoRepository {
    private final JdbcTemplate jdbc;

    public GestoPagoCatalogoRepository(@Qualifier("sfDatasource") DataSource datasource) {
        jdbc = new JdbcTemplate(datasource);
    }

    public List<CatalogoPais> consultarPaises() {
        return jdbc.query("SELECT id, nombre FROM gestopago_catalogo_paises ORDER BY nombre",
                (rs, fila) -> new CatalogoPais(rs.getString("id"), rs.getString("nombre"), rs.getString("id")));
    }

    public List<CatalogoNacionalidad> consultarNacionalidades() {
        return jdbc.query("SELECT id, nombre, id_pais FROM gestopago_catalogo_nacionalidades ORDER BY nombre",
                (rs, fila) -> new CatalogoNacionalidad(rs.getString("id"), rs.getString("nombre"), rs.getString("id_pais")));
    }

    public List<CatalogoOpcion> consultarOcupaciones() {
        return jdbc.query("SELECT id, nombre FROM gestopago_catalogo_ocupaciones ORDER BY nombre",
                (rs, fila) -> new CatalogoOpcion(rs.getString("id"), rs.getString("nombre"), null, null));
    }
}
