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

    @Test
    void railwayReconoceHttpsYLaIpRealSinDependerDeLaIpDelProxy() {
        var origen = railway();
        var request = solicitudRailway("203.0.113.20");
        request.addHeader("X-Forwarded-For", "198.51.100.40, 10.0.0.1");
        assertEquals("203.0.113.20", origen.direccion(request));
        org.junit.jupiter.api.Assertions.assertTrue(origen.transportePermitido(request));
        request.setRemoteAddr("2001:db8::15");
        assertEquals("203.0.113.20", origen.direccion(request));
        org.junit.jupiter.api.Assertions.assertTrue(origen.transportePermitido(request));
    }

    @Test
    void railwayMantieneElLimiteSeparadoParaCadaIp() {
        assertEquals("203.0.113.20", railway().direccion(solicitudRailway("203.0.113.20")));
        assertEquals("203.0.113.21", railway().direccion(solicitudRailway("203.0.113.21")));
    }

    @Test
    void railwayRechazaHttpYCabecerasDeProtocoloAusentesOAmbiguas() {
        for (String protocolo : List.of("http", "https,http", "", "ftp")) {
            var request = solicitudRailway("203.0.113.20");
            request.removeHeader("X-Forwarded-Proto");
            request.addHeader("X-Forwarded-Proto", protocolo);
            org.junit.jupiter.api.Assertions.assertFalse(railway().transportePermitido(request), protocolo);
        }
        var request = solicitudRailway("203.0.113.20");
        request.removeHeader("X-Forwarded-Proto");
        org.junit.jupiter.api.Assertions.assertFalse(railway().transportePermitido(request));
        request.addHeader("X-Forwarded-Proto", "https");
        request.addHeader("X-Forwarded-Proto", "https");
        org.junit.jupiter.api.Assertions.assertFalse(railway().transportePermitido(request));
    }

    @Test
    void railwayRechazaIpsAusentesInvalidasYDuplicadas() {
        for (String ip : List.of("", "ejemplo.com", "999.1.1.1", "127.1", "203.0.113.20,203.0.113.21", "203.0.113.20:443")) {
            var request = solicitudRailway(ip);
            assertEquals("desconocida", railway().direccion(request));
            org.junit.jupiter.api.Assertions.assertFalse(railway().transportePermitido(request), ip);
        }
        var request = solicitudRailway("203.0.113.20");
        request.removeHeader("X-Real-IP");
        org.junit.jupiter.api.Assertions.assertFalse(railway().transportePermitido(request));
        request.addHeader("X-Real-IP", "203.0.113.20");
        request.addHeader("X-Real-IP", "203.0.113.21");
        org.junit.jupiter.api.Assertions.assertFalse(railway().transportePermitido(request));
    }

    @Test
    void railwayAceptaDireccionIpv6() {
        var request = solicitudRailway("2001:db8::20");
        assertEquals("2001:db8:0:0:0:0:0:20", railway().direccion(request));
        org.junit.jupiter.api.Assertions.assertTrue(railway().transportePermitido(request));
    }

    @Test
    void fueraDeRailwayLasCabecerasNoHabilitanElAccesoPorSiSolas() {
        var origen = new GestoPagoOrigenSolicitud(new GestoPagoLimitesProperties(List.of(), true));
        var request = solicitudRailway("203.0.113.20");
        assertEquals("192.0.2.10", origen.direccion(request));
        org.junit.jupiter.api.Assertions.assertFalse(origen.transportePermitido(request));
    }

    @Test
    void railwayNoPermiteDesactivarLaExigenciaDeHttps() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
            () -> new GestoPagoLimitesProperties(List.of(), false, true));
    }

    private GestoPagoOrigenSolicitud railway() {
        return new GestoPagoOrigenSolicitud(new GestoPagoLimitesProperties(List.of(), true, true));
    }

    private MockHttpServletRequest solicitudRailway(String ip) {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("192.0.2.10");
        request.addHeader("X-Forwarded-Proto", "https");
        request.addHeader("X-Real-IP", ip);
        return request;
    }
}
