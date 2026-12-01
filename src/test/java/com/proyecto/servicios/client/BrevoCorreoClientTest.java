package com.proyecto.servicios.client;

import static org.junit.jupiter.api.Assertions.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.model.gestopago.BrevoCorreoRequest;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@SpringJUnitConfig(BrevoCorreoClientTest.Config.class)
class BrevoCorreoClientTest {
    private static final AtomicReference<String> BODY = new AtomicReference<>();
    private static final AtomicReference<String> KEY = new AtomicReference<>();
    private static final AtomicReference<String> METHOD = new AtomicReference<>();
    private static final HttpServer SERVER = iniciar();
    @Autowired private BrevoCorreoClient client;

    @DynamicPropertySource
    static void configurar(DynamicPropertyRegistry registry) {
        registry.add("gestopago.correo.base-url", () -> "http://127.0.0.1:" + SERVER.getAddress().getPort());
    }

    @AfterAll
    static void cerrar() { SERVER.stop(0); }

    @Test
    void usaLaRutaLaCabeceraYElContratoJsonDeBrevo() throws Exception {
        String clave = UUID.randomUUID().toString();
        var respuesta = client.enviar("prueba-local", new BrevoCorreoRequest(
                new BrevoCorreoRequest.Remitente("remitente@example.com", "Gesto Pago"),
                List.of(new BrevoCorreoRequest.Destinatario("cliente@gmail.com")),
                "Comprobante de pago fallido", "<p>Fallido</p>", "Fallido", Map.of("idempotencyKey", clave)));
        assertEquals("<mensaje-local>", respuesta.messageId());
        assertEquals("POST", METHOD.get());
        assertEquals("prueba-local", KEY.get());
        var json = new ObjectMapper().readTree(BODY.get());
        assertEquals("cliente@gmail.com", json.at("/to/0/email").asText());
        assertEquals("remitente@example.com", json.at("/sender/email").asText());
        assertEquals("<p>Fallido</p>", json.get("htmlContent").asText());
        assertEquals(clave, json.at("/headers/idempotencyKey").asText());
        assertFalse(json.has("apiKey"));
    }

    private static HttpServer iniciar() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/v3/smtp/email", exchange -> {
                KEY.set(exchange.getRequestHeaders().getFirst("api-key"));
                METHOD.set(exchange.getRequestMethod());
                BODY.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] body = "{\"messageId\":\"<mensaje-local>\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(201, body.length);
                try (var out = exchange.getResponseBody()) { out.write(body); }
            });
            server.start();
            return server;
        } catch (IOException exception) { throw new IllegalStateException(exception); }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableFeignClients(clients = BrevoCorreoClient.class)
    @ImportAutoConfiguration({FeignAutoConfiguration.class, HttpMessageConvertersAutoConfiguration.class,
            JacksonAutoConfiguration.class})
    static class Config {}
}
