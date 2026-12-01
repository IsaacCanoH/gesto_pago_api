package com.proyecto.servicios.model.gestopago;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record GestoPagoDisponibilidadRequest(
        @NotBlank @Pattern(regexp = "correo|curp|rfc") String campo,
        @NotBlank @Size(max = 100) String valor) {}
