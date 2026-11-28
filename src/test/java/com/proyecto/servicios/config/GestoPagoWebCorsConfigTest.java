package com.proyecto.servicios.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.filter.CorsFilter;

class GestoPagoWebCorsConfigTest {
    private final GestoPagoWebCorsConfig configuration = new GestoPagoWebCorsConfig();

    @Test
    void permitePreflightLocalConJwtSinPasarAlFiltroDeAutenticacion() throws Exception {
        MockHttpServletRequest request = preflight("http://localhost:5173", "POST");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reached = new AtomicBoolean();
        filter(null).doFilter(request, response, (req, res) -> reached.set(true));
        assertEquals(200, response.getStatus());
        assertEquals("http://localhost:5173", response.getHeader("Access-Control-Allow-Origin"));
        assertEquals("true", response.getHeader("Access-Control-Allow-Credentials"));
        assertFalse(reached.get());
    }

    @Test
    void rechazaOrigenNoAutorizado() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter(null).doFilter(preflight("https://otro.example", "POST"), response, (req, res) -> {});
        assertEquals(403, response.getStatus());
        assertNull(response.getHeader("Access-Control-Allow-Origin"));
    }

    @Test
    void rechazaMetodosQueLaWebNoUtiliza() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter(null).doFilter(preflight("http://localhost:5173", "DELETE"), response, (req, res) -> {});
        assertEquals(403, response.getStatus());
    }

    @Test
    void permiteConfigurarOrigenExplicitoSinAmpliarElPredeterminado() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter(List.of("https://web.example")).doFilter(preflight("http://localhost:5173", "POST"), response, (req, res) -> {});
        assertEquals(403, response.getStatus());
    }

    private CorsFilter filter(List<String> origins) {
        return configuration.gestoPagoWebCorsFilter(new GestoPagoWebProperties(origins)).getFilter();
    }

    private MockHttpServletRequest preflight(String origin, String method) {
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/auth/login");
        request.addHeader("Origin", origin);
        request.addHeader("Access-Control-Request-Method", method);
        request.addHeader("Access-Control-Request-Headers", "content-type,authorization");
        return request;
    }
}
