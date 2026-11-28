package com.proyecto.servicios.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.exception.GestoPagoAuthenticationException;
import com.proyecto.servicios.exception.GestoPagoExternalResponseException;
import com.proyecto.servicios.exception.GestoPagoPagoIndeterminadoException;

import feign.FeignException;
import feign.Request;
import feign.Response;

class GestoPagoIncidenciaPagoFactoryTest {
    private final GestoPagoIncidenciaPagoFactory factory = new GestoPagoIncidenciaPagoFactory(
            new ObjectMapper(), new GestoPagoRespuestaEnvioParser());

    @Test
    void conservaMensajeJsonExactoSinExponerLaExcepcionNiOtrosCampos() {
        var incidencia = factory.desde(new GestoPagoPagoIndeterminadoException(http(
                "{\"message\":\"  Acceso denegado por el proveedor.  \",\"token\":\"no-mostrar\"}",
                "application/json")));

        assertEquals("  Acceso denegado por el proveedor.  ", incidencia.mensajeProveedor());
        assertEquals(403, incidencia.codigoHttpProveedor());
        assertEquals("Gestopago respondió con un error HTTP 403.", incidencia.detalleComunicacion());
        assertFalse(incidencia.toString().contains("no-mostrar"));
        assertFalse(incidencia.toString().contains("Bearer"));
    }

    @Test
    void leeMensajeAnidadoXmlYTextoPlano() {
        assertEquals("Rechazo de prueba", factory.desde(http(
                "{\"mensaje\":{\"texto\":\"Rechazo de prueba\"}}", "application/json")).mensajeProveedor());
        assertEquals("Acceso denegado & no autorizado", factory.desde(http(
                "<RESPONSE><MENSAJE><TEXTO>Acceso denegado &amp; no autorizado</TEXTO></MENSAJE></RESPONSE>",
                "application/xml")).mensajeProveedor());
        assertEquals("Access denied", factory.desde(http("Access denied", "text/plain")).mensajeProveedor());
    }

    @Test
    void noPresentaHtmlJsonCompletoNiTrazaComoMensaje() {
        for (String body : List.of("<html><title>Blocked</title><body>no-mostrar</body></html>",
                "{\"token\":\"no-mostrar\"}", "{JSON inválido", "[\"no-mostrar\"]", "")) {
            var incidencia = factory.desde(http(body, "application/json"));
            assertNull(incidencia.mensajeProveedor());
            assertEquals(403, incidencia.codigoHttpProveedor());
        }
        assertNull(factory.desde(http("java.lang.Exception: no-mostrar\n at servicio.Metodo", "text/plain"))
                .mensajeProveedor());
    }

    @Test
    void xmlNoPermiteEntidadesExternasYConservaMensajesLargos() {
        String xml = "<!DOCTYPE RESPONSE [<!ENTITY secreto SYSTEM 'file:///archivo-inexistente'>]>"
                + "<RESPONSE><MENSAJE><TEXTO>&secreto;</TEXTO></MENSAJE></RESPONSE>";
        assertNull(factory.desde(http(xml, "application/xml")).mensajeProveedor());
        String mensaje = "Mensaje del proveedor. ".repeat(50);
        assertEquals(mensaje, factory.desde(http("{\"message\":\"" + mensaje + "\"}",
                "application/json")).mensajeProveedor());
    }

    @Test
    void timeoutConexionYRespuestaInvalidaTienenExplicacionSinInventarBloqueos() {
        var timeout = factory.desde(new GestoPagoPagoIndeterminadoException(
                new SocketTimeoutException("no-mostrar")));
        assertNull(timeout.mensajeProveedor());
        assertNull(timeout.codigoHttpProveedor());
        assertEquals("Se agotó el tiempo de espera al comunicarse con Gestopago.", timeout.detalleComunicacion());
        assertEquals("No fue posible establecer conexión con Gestopago.",
                factory.desde(new ConnectException("no-mostrar")).detalleComunicacion());
        assertEquals("Gestopago devolvió una respuesta que no fue posible interpretar.",
                factory.desde(new GestoPagoExternalResponseException("no-mostrar")).detalleComunicacion());
    }

    @Test
    void conservaElMensajeDeAutenticacionDelProveedor() {
        var incidencia = factory.desde(new GestoPagoAuthenticationException(
                "Token inválido", "Distribuidor no autorizado", null));
        assertEquals("Distribuidor no autorizado", incidencia.mensajeProveedor());
        assertNull(incidencia.codigoHttpProveedor());
    }

    private FeignException http(String body, String contentType) {
        var request = Request.create(Request.HttpMethod.POST, "https://proveedor.invalid?clave=no-mostrar",
                Map.of("Authorization", List.of("Bearer no-mostrar")), new byte[0], StandardCharsets.UTF_8, null);
        return FeignException.errorStatus("sendTx", Response.builder().request(request).status(403)
                .reason("Forbidden").headers(Map.of("Content-Type", List.of(contentType)))
                .body(body, StandardCharsets.UTF_8).build());
    }
}
