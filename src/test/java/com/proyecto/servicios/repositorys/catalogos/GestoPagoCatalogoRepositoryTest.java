package com.proyecto.servicios.repositorys.catalogos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.function.Function;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.model.catalogos.CatalogoNacionalidad;
import com.proyecto.servicios.model.catalogos.CatalogoOpcion;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

class GestoPagoCatalogoRepositoryTest {
    private final GestoPagoCatalogoRepository repository = new GestoPagoCatalogoRepository(
            new ObjectMapper(), new DefaultResourceLoader());

    @Test
    void todosLosCatalogosTienenIdentificadoresUnicosYRelacionesValidas() {
        var paises = repository.consultarPaises();
        verificarUnicos(paises, CatalogoOpcion::id);
        var idsEstados = new HashSet<String>();
        var idsMunicipios = new HashSet<String>();
        for (var pais : paises) {
            assertFalse(pais.nombre().isBlank());
            assertTrue(pais.id().matches("[A-Z]{2}"));
            for (var estado : repository.consultarEstados(pais.id())) {
                assertEquals(pais.id(), estado.idPais());
                assertFalse(estado.nombre().isBlank());
                assertTrue(idsEstados.add(estado.id()));
                assertTrue(repository.existeEstado(estado.id()));
                for (var municipio : repository.consultarMunicipios(estado.id())) {
                    assertEquals(estado.id(), municipio.idEstado());
                    assertFalse(municipio.nombre().isBlank());
                    assertTrue(idsMunicipios.add(municipio.id()));
                    assertTrue(municipio.codigo().matches("[0-9]{3}"));
                }
            }
        }
        assertEquals(2478, idsMunicipios.size());
        verificarUnicos(repository.consultarNacionalidades(), CatalogoNacionalidad::id);
        for (var nacionalidad : repository.consultarNacionalidades()) {
            assertTrue(repository.existePais(nacionalidad.idPais()));
            assertFalse(nacionalidad.nombre().isBlank());
        }
        verificarUnicos(repository.consultarOcupaciones(), CatalogoOpcion::id);
        assertTrue(repository.consultarOcupaciones().stream()
                .allMatch(opcion -> opcion.codigo().matches("[0-9]{4}") && !opcion.nombre().isBlank()
                        && opcion.nombre().length() <= 100));
    }

    @Test
    void lasColeccionesNoSePuedenModificarEntreSolicitudes() {
        assertThrows(UnsupportedOperationException.class, () -> repository.consultarPaises().clear());
        assertThrows(UnsupportedOperationException.class, () -> repository.consultarEstados("MX").clear());
        assertThrows(UnsupportedOperationException.class, () -> repository.consultarMunicipios("MX-11").clear());
        assertThrows(UnsupportedOperationException.class, () -> repository.consultarNacionalidades().clear());
        assertThrows(UnsupportedOperationException.class, () -> repository.consultarOcupaciones().clear());
    }

    @Test
    void fallaAlArrancarSiUnArchivoNoEstaDisponible() {
        var resources = new DefaultResourceLoader() {
            @Override
            public org.springframework.core.io.Resource getResource(String location) {
                return super.getResource("classpath:catalogos/no-existe.json");
            }
        };
        assertThrows(IllegalStateException.class,
                () -> new GestoPagoCatalogoRepository(new ObjectMapper(), resources));
    }

    private static <T> void verificarUnicos(List<T> opciones, Function<T, String> id) {
        assertFalse(opciones.isEmpty());
        assertEquals(opciones.size(), opciones.stream().map(id).distinct().count());
    }
}
