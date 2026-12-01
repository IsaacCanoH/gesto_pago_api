package com.proyecto.servicios.service.Impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.proyecto.servicios.support.GestoPagoCatalogoFixture;
import com.proyecto.servicios.repositorys.catalogos.GestoPagoCatalogoRepository;

import org.junit.jupiter.api.Test;

class GestoPagoCatalogoServiceImplTest {
    private final GestoPagoCatalogoServiceImpl service = new GestoPagoCatalogoServiceImpl(
            new GestoPagoCatalogoRepository(GestoPagoCatalogoFixture.crear()));

    @Test
    void consultaPaisesSinDistinguirAcentos() {
        var resultado = service.consultarPaises("mexico");
        assertEquals(1, resultado.size());
        assertEquals("MX", resultado.getFirst().id());
    }

    @Test
    void consultaNacionalidadesConReferenciaAlPais() {
        var resultado = service.consultarNacionalidades("mexicana");
        assertEquals(1, resultado.size());
        assertEquals("MX", resultado.get(0).idPais());
    }

    @Test
    void buscaOcupacionesPorNombreSinDistinguirAcentos() {
        var resultado = service.consultarOcupaciones("medico");
        assertFalse(resultado.isEmpty());
        assertTrue(resultado.stream().anyMatch(ocupacion -> "Médico".equals(ocupacion.nombre())));
        assertEquals(100, service.consultarOcupaciones(null).size());
    }

    @Test
    void busquedaVaciaDevuelveCatalogoYBusquedaSinCoincidenciasDevuelveListaVacia() {
        assertEquals(service.consultarOcupaciones(null), service.consultarOcupaciones("   "));
        assertTrue(service.consultarOcupaciones("no-existe-esta-ocupacion").isEmpty());
    }
}
