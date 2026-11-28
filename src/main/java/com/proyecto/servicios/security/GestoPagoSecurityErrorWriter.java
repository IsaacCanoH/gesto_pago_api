package com.proyecto.servicios.security;

import java.io.IOException;
import java.util.Map;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.model.GenericResponse;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class GestoPagoSecurityErrorWriter {
    private final ObjectMapper objectMapper;

    public void escribir(HttpServletResponse response, HttpStatus status, String mensaje, String motivo)
            throws IOException {
        response.setHeader("Cache-Control", "no-store");
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        objectMapper.writeValue(response.getOutputStream(), Map.of(
                "codigo", 1, "mensaje", mensaje, "motivo", motivo));
    }

    public void escribir(HttpServletResponse response, HttpStatus status, String mensaje)
            throws IOException {
        GenericResponse<Void> body = GenericResponse.error(mensaje);

        response.setHeader("Cache-Control", "no-store");
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
