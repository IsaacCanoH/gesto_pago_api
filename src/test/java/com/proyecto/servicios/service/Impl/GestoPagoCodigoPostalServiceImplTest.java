package com.proyecto.servicios.service.Impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.proyecto.servicios.entity.gestopago.GestoPagoCodigoPostal;
import com.proyecto.servicios.exception.GestoPagoCatalogoNoEncontradoException;
import com.proyecto.servicios.exception.GestoPagoClienteInvalidoException;
import com.proyecto.servicios.exception.GestoPagoCodigoPostalNoDisponibleException;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoCodigoPostalRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.util.ReflectionTestUtils;

class GestoPagoCodigoPostalServiceImplTest {
    private final GestoPagoCodigoPostalRepository repository = mock(GestoPagoCodigoPostalRepository.class);
    private final GestoPagoCodigoPostalServiceImpl service = new GestoPagoCodigoPostalServiceImpl(repository);

    @Test
    void devuelveLosDatosLocalesConCerosInicialesYColoniasSinRepetir() {
        var colonia = new GestoPagoCodigoPostal();
        ReflectionTestUtils.setField(colonia, "codigoPostal", "06700");
        ReflectionTestUtils.setField(colonia, "estado", "Ciudad de México");
        ReflectionTestUtils.setField(colonia, "municipio", "Cuauhtémoc");
        ReflectionTestUtils.setField(colonia, "colonia", "Roma Norte");
        when(repository.findByCodigoPostalOrderByColoniaAsc("06700"))
                .thenReturn(List.of(colonia, colonia));
        var datos = service.consultar("06700");
        assertEquals("06700", datos.codigoPostal());
        assertEquals("México", datos.pais());
        assertEquals("Ciudad de México", datos.estado());
        assertEquals("Cuauhtémoc", datos.municipio());
        assertEquals(1, datos.colonias().size());
        assertEquals("Roma Norte", datos.colonias().get(0).nombre());
        assertThrows(UnsupportedOperationException.class, () -> datos.colonias().clear());
    }

    @Test
    void rechazaCodigosInvalidosSinConsultarLaBase() {
        for (String codigo : new String[] {null, "", "1234", "123456", "abcde", " 06700", "０６７００"}) {
            assertThrows(GestoPagoClienteInvalidoException.class, () -> service.consultar(codigo));
        }
        verifyNoInteractions(repository);
    }

    @Test
    void distingueUnCodigoInexistenteDeUnaBaseNoDisponible() {
        when(repository.findByCodigoPostalOrderByColoniaAsc("00000")).thenReturn(List.of());
        assertThrows(GestoPagoCatalogoNoEncontradoException.class, () -> service.consultar("00000"));
        when(repository.findByCodigoPostalOrderByColoniaAsc("06700"))
                .thenThrow(new DataAccessResourceFailureException("detalle interno"));
        var error = assertThrows(GestoPagoCodigoPostalNoDisponibleException.class,
                () -> service.consultar("06700"));
        assertFalse(error.getMessage().contains("detalle interno"));
    }
}
