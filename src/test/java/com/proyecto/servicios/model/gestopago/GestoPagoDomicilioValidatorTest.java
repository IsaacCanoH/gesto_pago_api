package com.proyecto.servicios.model.gestopago;

import static org.junit.jupiter.api.Assertions.*;
import jakarta.validation.Validation;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class GestoPagoDomicilioValidatorTest {
    private Set<String> errores(GestoPagoDomicilioRequest request) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            return factory.getValidator().validate(request).stream()
                    .map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
        }
    }

    private GestoPagoDomicilioRequest domicilio(String pais, String codigo) {
        var request = new GestoPagoDomicilioRequest();
        request.setPais(pais);
        request.setCodigoPostal(codigo);
        request.setCalle("5th Avenue");
        request.setNumeroExterior("10A");
        request.setEstado("New York 1");
        request.setMunicipio("New York");
        request.setColonia("District 9");
        return request;
    }

    @Test
    void aceptaDomiciliosExtranjerosYLosCodigosAlfanumericos() {
        assertTrue(errores(domicilio("Estados Unidos", "10001-1234")).isEmpty());
        assertTrue(errores(domicilio("Canadá", "H2Y 1C6")).isEmpty());
        assertTrue(errores(domicilio("Reino Unido", "SW1A 1AA")).isEmpty());
    }

    @Test
    void conservaCincoDigitosEnMexicoYLosNombresDelCatalogoPostal() {
        var request = domicilio("México", "37803");
        request.setMunicipio("San Pedro-Garza García");
        request.setColonia("Zona 1-A");
        assertTrue(errores(request).isEmpty());
        for (String codigo : new String[]{"1234", "123456", "H2Y 1C6"}) {
            request.setCodigoPostal(codigo);
            assertEquals(Set.of("codigoPostal"), errores(request));
        }
    }

    @Test
    void compruebaLaDireccionResultanteDeUnaActualizacionParcial() {
        var domicilio = new com.proyecto.servicios.entity.gestopago.GestoPagoDomicilio();
        domicilio.setPais("México");
        domicilio.setCodigoPostal("123");
        assertThrows(com.proyecto.servicios.exception.GestoPagoClienteInvalidoException.class,
                () -> com.proyecto.servicios.validation.GestoPagoDomicilioValidator.validar(domicilio));
        domicilio.setPais("Canadá");
        domicilio.setCodigoPostal("H2Y 1C6");
        domicilio.setEstado("Québec 1");
        assertDoesNotThrow(() -> com.proyecto.servicios.validation.GestoPagoDomicilioValidator.validar(domicilio));
    }

    @Test
    void rechazaSimbolosEnLosCamposDeCapturaManualYRespetaLimites() {
        var request = domicilio("Estados Unidos", "10001");
        request.setEstado("New@York");
        request.setMunicipio("City#1");
        request.setColonia("District<script>");
        request.setCalle("Street!");
        request.setNumeroInterior("#4");
        assertEquals(Set.of("estado", "municipio", "colonia", "calle", "numeroInterior"), errores(request));
        request = domicilio("Canadá", "A".repeat(21));
        assertEquals(Set.of("codigoPostal"), errores(request));
    }
}
