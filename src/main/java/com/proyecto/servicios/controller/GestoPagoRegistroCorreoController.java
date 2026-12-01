package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.gestopago.*;
import com.proyecto.servicios.service.GestoPagoRegistroCorreoService;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/clientes/registro/correo")
public class GestoPagoRegistroCorreoController {
    private final GestoPagoRegistroCorreoService service;

    @PostMapping("/solicitar")
    public GenericResponse<GestoPagoRegistroCorreoResponse> solicitar(@Valid @RequestBody GestoPagoRegistroCorreoRequest request) {
        return GenericResponse.exito("Código de verificación enviado", service.solicitar(request.correo()));
    }

    @PostMapping("/confirmar")
    public GenericResponse<Map<String, Instant>> confirmar(@Valid @RequestBody GestoPagoRegistroCorreoRequest.Confirmar request) {
        return GenericResponse.exito("Correo verificado", Map.of("verificadoHasta", service.confirmar(request.idVerificacion(), request.codigo())));
    }
}
