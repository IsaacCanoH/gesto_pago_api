package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoDisponibilidadRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoDisponibilidadResponse;
import com.proyecto.servicios.service.GestoPagoDisponibilidadService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class GestoPagoDisponibilidadController {
    private final GestoPagoDisponibilidadService service;

    @PostMapping(value = "/clientes/registro/disponibilidad", consumes = MediaType.APPLICATION_JSON_VALUE)
    public GenericResponse<GestoPagoDisponibilidadResponse> consultar(@Valid @RequestBody GestoPagoDisponibilidadRequest request) {
        return GenericResponse.exito("Disponibilidad consultada", service.consultar(request));
    }
}
