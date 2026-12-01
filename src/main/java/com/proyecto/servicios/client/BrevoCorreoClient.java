package com.proyecto.servicios.client;

import com.proyecto.servicios.model.gestopago.BrevoCorreoRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "brevoCorreo", url = "${gestopago.correo.base-url}")
public interface BrevoCorreoClient {
    @PostMapping(value = "/v3/smtp/email", consumes = "application/json")
    BrevoCorreoRequest.Respuesta enviar(@RequestHeader("api-key") String apiKey,
            @RequestBody BrevoCorreoRequest request);
}
