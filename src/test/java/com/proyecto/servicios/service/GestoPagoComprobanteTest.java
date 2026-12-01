package com.proyecto.servicios.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.client.BrevoCorreoClient;
import com.proyecto.servicios.config.GestoPagoCorreoProperties;
import com.proyecto.servicios.entity.gestopago.*;
import com.proyecto.servicios.model.gestopago.*;
import com.proyecto.servicios.repositorys.correos.GestoPagoComprobanteRepository;
import com.proyecto.servicios.repositorys.correos.GestoPagoComprobanteRepository.Pendiente;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoUsuarioRepository;
import feign.FeignException;
import feign.Request;
import feign.Response;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class GestoPagoComprobanteTest {
    private final GestoPagoComprobanteRepository cola = mock(GestoPagoComprobanteRepository.class);
    private final BrevoCorreoClient client = mock(BrevoCorreoClient.class);
    private final GestoPagoCorreoProperties config = configuracion();
    private final GestoPagoComprobanteEnvioService envios = new GestoPagoComprobanteEnvioService(
            cola, client, config, new ObjectMapper());
    private final Pendiente pendiente = new Pendiente(1,
            new GestoPagoComprobanteCorreo("cliente@gmail.com", "Comprobante", "<p>Pago</p>", "Pago"),
            UUID.randomUUID(), UUID.randomUUID(), 1);

    @Test
    void comprobanteIncluyeLeyendaOriginalConSaltosYEscapaHtml() {
        var usuario = usuario();
        var pago = pago(GestoPagoEstadoPago.EXITOSO, usuario);
        pago.setLeyendaProducto("Válido por 30 días.<br>Conserva <script>tu recibo</script>.");
        var correo = new GestoPagoComprobanteRenderer().crear(pago, usuario);
        assertFalse(correo.html().contains("Leyenda del producto"));
        assertFalse(correo.texto().contains("Leyenda del producto"));
        assertTrue(correo.html().contains("Válido por 30 días.<br>Conserva &lt;script&gt;"));
        assertFalse(correo.html().contains("<script>"));
        assertTrue(correo.texto().contains("Válido por 30 días.\nConserva"));
    }

    @Test
    void construyeComprobanteExitosoConCuentaProtegidaYSinErrores() {
        var usuario = usuario();
        var pago = pago(GestoPagoEstadoPago.EXITOSO, usuario);
        pago.setMensajeProveedor("Este mensaje no debe aparecer");
        var correo = new GestoPagoComprobanteRenderer().crear(pago, usuario);
        assertEquals("cliente@gmail.com", correo.destinatario());
        assertTrue(correo.asunto().contains("exitoso"));
        assertTrue(correo.html().contains("**** 0724"));
        assertFalse(correo.html().contains(pago.getCuenta().getNumeroCuenta()));
        assertTrue(correo.texto().contains("$100.00 MXN"));
        assertTrue(correo.texto().contains("018347"));
        assertTrue(correo.html().contains("15/11/2026 14:32"));
        assertFalse(correo.html().contains("Motivo de fallo"));
        assertFalse(correo.html().contains("Este mensaje no debe aparecer"));
    }

    @Test
    void incluyeLosMotivosDelFalloComoTextoSeguroSinAutorizacion() {
        var usuario = usuario();
        var pago = pago(GestoPagoEstadoPago.FALLIDO, usuario);
        pago.setMensajeProveedor("<script>alert(1)</script> & Rechazado");
        pago.setDetalleComunicacion("Gestopago respondió con un error HTTP 403.");
        var correo = new GestoPagoComprobanteRenderer().crear(pago, usuario);
        assertTrue(correo.asunto().contains("fallido"));
        assertTrue(correo.html().contains("Motivo de fallo"));
        assertTrue(correo.html().contains("Mensaje de GestoPago"));
        assertTrue(correo.html().contains("&lt;script&gt;"));
        assertFalse(correo.html().contains("<script>"));
        assertTrue(correo.texto().contains(pago.getMensajeProveedor()));
        assertFalse(correo.html().contains("Autorización"));
    }

    @Test
    void noEncolaNiConstruyeComprobantesParaPagosPendientes() {
        var usuarios = mock(GestoPagoUsuarioRepository.class);
        var renderer = new GestoPagoComprobanteRenderer();
        var service = new GestoPagoComprobanteService(usuarios, cola, renderer);
        var usuario = usuario();
        var pago = pago(GestoPagoEstadoPago.PENDIENTE, usuario);
        service.encolar(pago);
        verifyNoInteractions(usuarios, cola);
        assertThrows(IllegalArgumentException.class, () -> renderer.crear(pago, usuario));
    }

    @Test
    void usaElCorreoDelUsuarioDelPagoParaEncolarElComprobante() {
        var usuarios = mock(GestoPagoUsuarioRepository.class);
        var usuario = usuario();
        when(usuarios.findByCliente_Id(7)).thenReturn(Optional.of(usuario));
        new GestoPagoComprobanteService(usuarios, cola, new GestoPagoComprobanteRenderer())
                .encolar(pago(GestoPagoEstadoPago.FALLIDO, usuario));
        var captor = ArgumentCaptor.forClass(GestoPagoComprobanteCorreo.class);
        verify(cola).encolar(eq(1L), captor.capture());
        assertEquals(usuario.getCorreo(), captor.getValue().destinatario());
    }

    @Test
    void enviaConLaMismaClaveDeIdempotenciaYGuardaLaAceptacionDeBrevo() {
        when(cola.reclamar()).thenReturn(Optional.of(pendiente));
        when(client.enviar(anyString(), any())).thenReturn(new BrevoCorreoRequest.Respuesta("mensaje-id"));
        assertTrue(envios.enviarSiguiente());
        var captor = ArgumentCaptor.forClass(BrevoCorreoRequest.class);
        verify(client).enviar(eq("clave-de-prueba"), captor.capture());
        assertEquals(config.getSenderEmail(), captor.getValue().sender().email());
        assertEquals("cliente@gmail.com", captor.getValue().to().get(0).email());
        assertEquals(pendiente.claveIdempotencia().toString(), captor.getValue().headers().get("idempotencyKey"));
        verify(cola).enviado(pendiente, "mensaje-id");
        verify(cola, never()).fallido(any(), anyInt(), anyBoolean());
    }

    @Test
    void noConsumeLaColaSiLaConfiguracionNoEstaLista() {
        config.setApiKey("");
        assertFalse(envios.enviarSiguiente());
        verifyNoInteractions(cola, client);
    }

    @Test
    void noLlamaABrevoSiNoHayPendientes() {
        when(cola.reclamar()).thenReturn(Optional.empty());
        assertFalse(envios.enviarSiguiente());
        verifyNoInteractions(client);
    }

    @Test
    void reintentaErroresTemporalesYDetieneRechazosDefinitivos() {
        for (int codigo : new int[] {400, 401, 403, 408, 429, 500, 503}) {
            reset(cola, client);
            when(cola.reclamar()).thenReturn(Optional.of(pendiente));
            when(client.enviar(anyString(), any())).thenThrow(error(codigo, "{}"));
            assertTrue(envios.enviarSiguiente());
            verify(cola).fallido(pendiente, codigo, codigo == 408 || codigo == 429 || codigo >= 500);
            verify(cola, never()).enviado(any(), any());
        }
    }

    @Test
    void reconoceUnaAceptacionAnteriorSinEnviarUnSegundoMensaje() {
        when(cola.reclamar()).thenReturn(Optional.of(pendiente));
        when(client.enviar(anyString(), any())).thenThrow(error(400,
                "{\"code\":\"duplicate_parameter\",\"message\":\"Email for the idempotency key has already been processed\"}"));
        assertTrue(envios.enviarSiguiente());
        verify(cola).enviado(pendiente, null);
        verify(cola, never()).fallido(any(), anyInt(), anyBoolean());
    }

    @Test
    void unaRespuestaIncompletaOUnFalloDeRedConservanElComprobante() {
        when(cola.reclamar()).thenReturn(Optional.of(pendiente));
        when(client.enviar(anyString(), any())).thenReturn(new BrevoCorreoRequest.Respuesta(null));
        assertTrue(envios.enviarSiguiente());
        verify(cola).fallido(pendiente, -1, true);
        reset(client, cola);
        when(cola.reclamar()).thenReturn(Optional.of(pendiente));
        when(client.enviar(anyString(), any())).thenThrow(new IllegalStateException("Sin conexión"));
        assertTrue(envios.enviarSiguiente());
        verify(cola).fallido(pendiente, -1, true);
    }

    private static GestoPagoCorreoProperties configuracion() {
        var properties = new GestoPagoCorreoProperties();
        properties.setApiKey("clave-de-prueba");
        properties.setSenderEmail("remitente@gmail.com");
        properties.setSenderName("GestoPago");
        return properties;
    }

    private static GestoPagoUsuario usuario() {
        var cliente = new GestoPagoCliente();
        cliente.setId(7); cliente.setNombre("Ana"); cliente.setApellidoPaterno("López"); cliente.setApellidoMaterno("Díaz");
        var usuario = new GestoPagoUsuario();
        usuario.setCliente(cliente); usuario.setCorreo("cliente@gmail.com");
        return usuario;
    }

    private static GestoPagoPago pago(GestoPagoEstadoPago estado, GestoPagoUsuario usuario) {
        var cuenta = new GestoPagoCuenta();
        cuenta.setCliente(usuario.getCliente()); cuenta.setNumeroCuenta("12345678901234560724");
        var producto = new GestoPagoProducto();
        producto.setServicio("Telcel"); producto.setProducto("Recarga móvil $100");
        var pago = new GestoPagoPago();
        pago.setId(1L); pago.setCuenta(cuenta); pago.setProducto(producto);
        pago.setMontoPago(new BigDecimal("100.00")); pago.setEstatus(estado);
        pago.setUpc("P123456789"); pago.setNumeroAutorizacion("018347");
        pago.setFechaResolucion(Instant.parse("2026-11-15T20:32:00Z"));
        return pago;
    }

    private static FeignException error(int status, String body) {
        var request = Request.create(Request.HttpMethod.POST, "https://api.brevo.com/v3/smtp/email",
                Map.of(), new byte[0], StandardCharsets.UTF_8, null);
        return FeignException.errorStatus("enviar", Response.builder().status(status).reason("Error")
                .request(request).headers(Map.of()).body(body, StandardCharsets.UTF_8).build());
    }
}
