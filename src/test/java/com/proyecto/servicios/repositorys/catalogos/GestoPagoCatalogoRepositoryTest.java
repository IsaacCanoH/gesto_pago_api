package com.proyecto.servicios.repositorys.catalogos;

import static org.junit.jupiter.api.Assertions.*;
import com.proyecto.servicios.model.catalogos.CatalogoNacionalidad;
import com.proyecto.servicios.model.catalogos.CatalogoOpcion;
import com.proyecto.servicios.model.catalogos.CatalogoPais;
import com.proyecto.servicios.support.GestoPagoCatalogoFixture;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class GestoPagoCatalogoRepositoryTest {
    private final javax.sql.DataSource datasource = GestoPagoCatalogoFixture.crear();
    private final GestoPagoCatalogoRepository repository = new GestoPagoCatalogoRepository(datasource);

    @Test
    void cargaPaisesNacionalidadesYOcupacionesConIdentificadoresUnicos() {
        var paises = repository.consultarPaises();
        assertEquals(250, paises.size());
        assertEquals(paises.size(), paises.stream().map(CatalogoPais::id).distinct().count());
        assertTrue(paises.stream().anyMatch(p -> p.id().equals("MX") && p.nombre().equals("México")));
        var nacionalidades = repository.consultarNacionalidades();
        assertEquals(72, nacionalidades.size());
        assertEquals(nacionalidades.size(), nacionalidades.stream().map(CatalogoNacionalidad::id).distinct().count());
        assertTrue(nacionalidades.stream().allMatch(n -> paises.stream().anyMatch(c -> c.id().equals(n.idPais()))));
        var ocupaciones = repository.consultarOcupaciones();
        assertEquals(100, ocupaciones.size());
        assertEquals(ocupaciones.size(), ocupaciones.stream().map(CatalogoOpcion::id).distinct().count());
        for (String nombre : new String[]{"Carpintero", "Enfermero", "Médico", "Dentista", "Maestro", "Trabajador social", "Agente inmobiliario"}) {
            assertTrue(ocupaciones.stream().anyMatch(o -> nombre.equals(o.nombre())));
        }
        assertTrue(ocupaciones.stream().allMatch(o -> !o.nombre().contains("…") && !o.nombre().contains("...")
                && !o.nombre().equalsIgnoreCase("Desempleado") && o.descripcion() == null));
    }

    @Test
    void consultaLaTablaEnCadaSolicitudSinDependerDeArchivosJson() {
        new JdbcTemplate(datasource).update("UPDATE gestopago_catalogo_ocupaciones SET nombre = ? WHERE id = ?",
                "Carpintero actualizado", "carpintero");
        assertTrue(repository.consultarOcupaciones().stream().anyMatch(o -> o.nombre().equals("Carpintero actualizado")));
    }

    @Test
    void lasNacionalidadesMantienenLaReferenciaAUnPaisExistente() {
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> new JdbcTemplate(datasource).update("INSERT INTO gestopago_catalogo_nacionalidades (id, nombre, id_pais) VALUES ('ZZ', 'Prueba', 'ZZ')"));
    }
}
