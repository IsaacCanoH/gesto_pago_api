package com.proyecto.servicios.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.proyecto.servicios.exception.GestoPagoClienteInvalidoException;
import com.proyecto.servicios.model.gestopago.GestoPagoDisponibilidadRequest;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoClienteRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoUsuarioRepository;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

class GestoPagoDisponibilidadServiceTest {
    private final GestoPagoClienteRepository clientes = mock(GestoPagoClienteRepository.class);
    private final GestoPagoUsuarioRepository usuarios = mock(GestoPagoUsuarioRepository.class);

    @Test
    void consultaLosTresCamposNormalizadosSinDevolverDatosPersonales() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var service = new GestoPagoDisponibilidadService(clientes, usuarios, factory.getValidator());
            when(usuarios.existsByCorreoIgnoreCase("cliente@gmail.com")).thenReturn(true);
            when(clientes.existsByCurpIgnoreCase("LOHM981115MDFPRR01")).thenReturn(true);
            when(clientes.existsByRfcIgnoreCase("LOHM981115AB1")).thenReturn(true);
            assertFalse(service.consultar(new GestoPagoDisponibilidadRequest("correo", " Cliente@GMAIL.com ")).disponible());
            assertFalse(service.consultar(new GestoPagoDisponibilidadRequest("curp", "lohm981115mdfprr01")).disponible());
            assertFalse(service.consultar(new GestoPagoDisponibilidadRequest("rfc", "lohm981115ab1")).disponible());
            assertTrue(service.consultar(new GestoPagoDisponibilidadRequest("correo", "nuevo@gmail.com")).disponible());
        }
    }

    @Test
    void rechazaCamposYFormatosInvalidosAntesDeConsultarLaBase() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var service = new GestoPagoDisponibilidadService(clientes, usuarios, factory.getValidator());
            for (var request : new GestoPagoDisponibilidadRequest[] {
                    null, new GestoPagoDisponibilidadRequest(null, "x"),
                    new GestoPagoDisponibilidadRequest("contrasena", "Clave12!"),
                    new GestoPagoDisponibilidadRequest("correo", null),
                    new GestoPagoDisponibilidadRequest("correo", "cliente@outlook.com"),
                    new GestoPagoDisponibilidadRequest("curp", "123456789012345678"),
                    new GestoPagoDisponibilidadRequest("rfc", "123")}) {
                assertThrows(GestoPagoClienteInvalidoException.class, () -> service.consultar(request));
            }
            verifyNoInteractions(clientes, usuarios);
        }
    }
}
