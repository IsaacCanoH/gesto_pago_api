package com.proyecto.servicios.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.client.BrevoCorreoClient;
import com.proyecto.servicios.config.GestoPagoCorreoProperties;
import com.proyecto.servicios.model.gestopago.BrevoCorreoRequest;
import com.proyecto.servicios.repositorys.correos.GestoPagoComprobanteRepository;
import feign.FeignException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class GestoPagoComprobanteEnvioService {
    private final GestoPagoComprobanteRepository comprobantes;
    private final BrevoCorreoClient client;
    private final GestoPagoCorreoProperties properties;
    private final ObjectMapper mapper;

    public boolean enviarSiguiente() {
        if (!properties.configurado()) return false;
        var siguiente = comprobantes.reclamar();
        if (siguiente.isEmpty()) return false;
        var pendiente = siguiente.get();
        var correo = pendiente.correo();
        var request = new BrevoCorreoRequest(
                new BrevoCorreoRequest.Remitente(properties.getSenderEmail(), properties.getSenderName()),
                List.of(new BrevoCorreoRequest.Destinatario(correo.destinatario())),
                correo.asunto(), correo.html(), correo.texto(),
                Map.of("idempotencyKey", pendiente.claveIdempotencia().toString()));
        BrevoCorreoRequest.Respuesta respuesta;
        try {
            respuesta = client.enviar(properties.getApiKey(), request);
        } catch (FeignException exception) {
            if (duplicado(exception)) {
                comprobantes.enviado(pendiente, null);
            } else {
                int codigo = exception.status();
                comprobantes.fallido(pendiente, codigo,
                        codigo < 0 || codigo == 408 || codigo == 429 || codigo >= 500);
                log.warn("No se envió el comprobante del pago id={}; HTTP={}, intento={}",
                        pendiente.pagoId(), codigo, pendiente.intentos());
            }
            return true;
        } catch (RuntimeException exception) {
            comprobantes.fallido(pendiente, -1, true);
            log.warn("No se envió el comprobante del pago id={}; tipo={}",
                    pendiente.pagoId(), exception.getClass().getSimpleName());
            return true;
        }
        if (respuesta == null || respuesta.messageId() == null || respuesta.messageId().isBlank()) {
            comprobantes.fallido(pendiente, -1, true);
            return true;
        }
        comprobantes.enviado(pendiente, respuesta.messageId());
        return true;
    }

    private boolean duplicado(FeignException error) {
        if (error.status() != 400) return false;
        try {
            var body = mapper.readTree(error.contentUTF8());
            return body != null && "duplicate_parameter".equals(body.path("code").asText())
                    && body.path("message").asText().toLowerCase(java.util.Locale.ROOT).contains("idempotency");
        } catch (java.io.IOException | IllegalArgumentException exception) {
            return false;
        }
    }
}
