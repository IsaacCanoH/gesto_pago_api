package com.proyecto.servicios.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import com.proyecto.servicios.config.GestoPagoLimitesProperties;

class GestoPagoOrigenSolicitudTest {
    @Test
    void ignoraIpFalsificadaDesdeUnaConexionNoConfiable() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("192.0.2.10");
        request.addHeader("X-Forwarded-For", "203.0.113.5");
        assertEquals("192.0.2.10", new GestoPagoOrigenSolicitud(new GestoPagoLimitesProperties(List.of())).direccion(request));
    }

    @Test
    void tomaElPrimerSaltoNoConfiableDesdeLaDerecha() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "203.0.113.99, 192.0.2.15, 10.0.0.2");
        assertEquals("192.0.2.15", new GestoPagoOrigenSolicitud(new GestoPagoLimitesProperties(List.of("10.0.0.0/24"))).direccion(request));
    }

    @Test
    void cabeceraInvalidaNoResuelveNombresNiSustituyeElOrigen() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "ejemplo.com");
        assertEquals("10.0.0.1", new GestoPagoOrigenSolicitud(new GestoPagoLimitesProperties(List.of("10.0.0.1"))).direccion(request));
    }

    @Test
    void httpsSoloAceptaLaCabeceraDeUnProxyConfiable() {
        var origen = new GestoPagoOrigenSolicitud(new GestoPagoLimitesProperties(List.of("10.0.0.0/24"), true));
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("192.0.2.5");
        request.addHeader("X-Forwarded-Proto", "https");
        org.junit.jupiter.api.Assertions.assertFalse(origen.transportePermitido(request));
        request.setRemoteAddr("10.0.0.1");
        org.junit.jupiter.api.Assertions.assertTrue(origen.transportePermitido(request));
        request.removeHeader("X-Forwarded-Proto");
        org.junit.jupiter.api.Assertions.assertFalse(origen.transportePermitido(request));
        request.setSecure(true);
        org.junit.jupiter.api.Assertions.assertTrue(origen.transportePermitido(request));
    }
}
