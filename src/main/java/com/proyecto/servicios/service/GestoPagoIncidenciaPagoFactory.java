package com.proyecto.servicios.service;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeoutException;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.exception.GestoPagoAuthenticationException;
import com.proyecto.servicios.exception.GestoPagoExternalResponseException;
import com.proyecto.servicios.model.gestopago.GestoPagoIncidenciaPago;

import feign.FeignException;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class GestoPagoIncidenciaPagoFactory {
    private final ObjectMapper objectMapper;
    private final GestoPagoRespuestaEnvioParser parser;

    public GestoPagoIncidenciaPago desde(Throwable error) {
        FeignException http = buscarCausa(error, FeignException.class);
        Integer codigo = http != null && http.status() >= 100 && http.status() <= 599
                ? http.status() : null;
        String mensaje = http == null ? null : extraerMensaje(http);
        GestoPagoAuthenticationException autenticacion =
                buscarCausa(error, GestoPagoAuthenticationException.class);
        if (mensaje == null && autenticacion != null) {
            mensaje = autenticacion.getMensajeProveedor();
        }
        return new GestoPagoIncidenciaPago(mensaje, describir(error, codigo), codigo);
    }

    private String describir(Throwable error, Integer codigo) {
        if (codigo != null) {
            return "Gestopago respondió con un error HTTP " + codigo + ".";
        }
        if (buscarCausa(error, SocketTimeoutException.class) != null
                || buscarCausa(error, TimeoutException.class) != null) {
            return "Se agotó el tiempo de espera al comunicarse con Gestopago.";
        }
        if (buscarCausa(error, ConnectException.class) != null
                || buscarCausa(error, UnknownHostException.class) != null) {
            return "No fue posible establecer conexión con Gestopago.";
        }
        if (buscarCausa(error, GestoPagoAuthenticationException.class) != null) {
            return "No fue posible autenticar la conexión con Gestopago.";
        }
        if (buscarCausa(error, GestoPagoExternalResponseException.class) != null) {
            return "Gestopago devolvió una respuesta que no fue posible interpretar.";
        }
        return "No fue posible confirmar la respuesta de Gestopago.";
    }

    private String extraerMensaje(FeignException error) {
        String body = error.contentUTF8();
        if (body == null || body.isBlank() || body.length() > 65_536) {
            return null;
        }
        String inicio = body.stripLeading();
        try {
            if (inicio.startsWith("{")) {
                JsonNode json = objectMapper.readTree(body);
                for (String ruta : new String[] {
                        "/mensaje/texto", "/mensaje/TEXTO", "/MENSAJE/TEXTO",
                        "/error/message", "/error/mensaje", "/message", "/mensaje",
                        "/error_description", "/detail", "/error" }) {
                    JsonNode valor = json.at(ruta);
                    if (valor.isTextual() && !valor.textValue().isBlank()) {
                        return valor.textValue();
                    }
                }
                return null;
            }
            if (inicio.startsWith("<")) {
                return parser.extraerMensaje(body);
            }
        } catch (JsonProcessingException | GestoPagoExternalResponseException e) {
            return null;
        }
        boolean textoPlano = error.responseHeaders().entrySet().stream()
                .anyMatch(header -> header.getKey().equalsIgnoreCase("Content-Type")
                        && header.getValue().stream()
                                .anyMatch(value -> value.toLowerCase(java.util.Locale.ROOT)
                                        .startsWith("text/plain")));
        return textoPlano && body.lines().count() == 1 && !body.contains("Exception")
                && !body.contains(" at ") ? body : null;
    }

    private <T extends Throwable> T buscarCausa(Throwable error, Class<T> tipo) {
        Throwable actual = error;
        for (int nivel = 0; actual != null && nivel < 16; nivel++, actual = actual.getCause()) {
            if (tipo.isInstance(actual)) {
                return tipo.cast(actual);
            }
        }
        return null;
    }
}
