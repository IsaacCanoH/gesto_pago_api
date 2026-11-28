package com.proyecto.servicios.service.Impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.exception.GestoPagoCatalogoNoEncontradoException;
import com.proyecto.servicios.repositorys.catalogos.GestoPagoCatalogoRepository;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

class GestoPagoCatalogoServiceImplTest {
    private final GestoPagoCatalogoServiceImpl service = new GestoPagoCatalogoServiceImpl(
            new GestoPagoCatalogoRepository(new ObjectMapper(), new DefaultResourceLoader()));

    @Test
    void filtraPaisesSinDistinguirAcentosMayusculasOEspaciosExternos() {
        var resultado = service.consultarPaises("  MEXICO  ");
        assertEquals(1, resultado.size());
        assertEquals("MX", resultado.get(0).id());
        assertEquals("México", resultado.get(0).nombre());
    }

    @Test
    void consultaEstadosDelPaisSolicitado() {
        var resultado = service.consultarEstados("mx", null);
        assertEquals(32, resultado.size());
        assertTrue(resultado.stream().allMatch(estado -> "MX".equals(estado.idPais())));
        assertEquals("Guanajuato", service.consultarEstados("MX", "guanajuato").get(0).nombre());
    }

    @Test
    void consultaMunicipiosUnicamenteDelEstadoSolicitado() {
        var resultado = service.consultarMunicipios("mx-11", null);
        assertEquals(46, resultado.size());
        assertTrue(resultado.stream().allMatch(municipio -> "MX-11".equals(municipio.idEstado())));
        assertTrue(resultado.stream().anyMatch(municipio -> "Dolores Hidalgo Cuna de la Independencia Nacional"
                .equals(municipio.nombre())));
    }

    @Test
    void devuelveListaVaciaSiElEstadoNoTieneMunicipiosImportados() {
        var estado = service.consultarEstados("US", null).get(0);
        assertTrue(service.consultarMunicipios(estado.id(), null).isEmpty());
    }

    @Test
    void rechazaPadresInexistentesSinConfundirlosConCatalogosVacios() {
        assertThrows(GestoPagoCatalogoNoEncontradoException.class,
                () -> service.consultarEstados("ZZ", null));
        assertThrows(GestoPagoCatalogoNoEncontradoException.class,
                () -> service.consultarMunicipios("MX-99", null));
    }

    @Test
    void consultaNacionalidadesConReferenciaAlPais() {
        var resultado = service.consultarNacionalidades("mexicana");
        assertEquals(1, resultado.size());
        assertEquals("MX", resultado.get(0).idPais());
    }

    @Test
    void buscaOcupacionesPorNombreSinDistinguirAcentos() {
        var resultado = service.consultarOcupaciones("tecnico electrico");
        assertFalse(resultado.isEmpty());
        assertTrue(resultado.stream().anyMatch(ocupacion -> "2641".equals(ocupacion.codigo())));
        assertEquals(490, service.consultarOcupaciones(null).size());
    }

    @Test
    void busquedaVaciaDevuelveCatalogoYBusquedaSinCoincidenciasDevuelveListaVacia() {
        assertEquals(service.consultarPaises(null), service.consultarPaises("   "));
        assertTrue(service.consultarOcupaciones("no-existe-esta-ocupacion").isEmpty());
    }
}
