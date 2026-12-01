package com.proyecto.servicios.controller;

import java.util.List;

import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.catalogos.CatalogoNacionalidad;
import com.proyecto.servicios.model.catalogos.CatalogoOpcion;
import com.proyecto.servicios.model.catalogos.CatalogoPais;
import com.proyecto.servicios.service.GestoPagoCatalogoService;
import com.proyecto.servicios.service.GestoPagoCodigoPostalService;
import com.proyecto.servicios.model.catalogos.CatalogoCodigoPostal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/catalogos", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@Tag(name = "Catálogos")
public class GestoPagoCatalogoController {
    private final GestoPagoCatalogoService catalogoService;

    private final GestoPagoCodigoPostalService codigoPostalService;

    @GetMapping("/codigos-postales/{codigoPostal}")
    @Operation(summary = "Consultar dirección y colonias por código postal de México")
    public ResponseEntity<GenericResponse<CatalogoCodigoPostal>> consultarCodigoPostal(
            @PathVariable String codigoPostal) {
        return ResponseEntity.ok(GenericResponse.exito("Código postal consultado",
                codigoPostalService.consultar(codigoPostal)));
    }

    @GetMapping("/paises")
    @Operation(summary = "Consultar países disponibles")
    public ResponseEntity<GenericResponse<List<CatalogoPais>>> consultarPaises(
            @RequestParam(required = false) String busqueda) {
        return ResponseEntity.ok(GenericResponse.exito("Países consultados", catalogoService.consultarPaises(busqueda)));
    }

    @GetMapping("/nacionalidades")
    @Operation(summary = "Consultar nacionalidades disponibles en español")
    public ResponseEntity<GenericResponse<List<CatalogoNacionalidad>>> consultarNacionalidades(
            @RequestParam(required = false) String busqueda) {
        return ResponseEntity.ok(GenericResponse.exito("Nacionalidades consultadas",
                catalogoService.consultarNacionalidades(busqueda)));
    }

    @GetMapping("/ocupaciones")
    @Operation(summary = "Consultar profesiones y oficios disponibles")
    public ResponseEntity<GenericResponse<List<CatalogoOpcion>>> consultarOcupaciones(
            @RequestParam(required = false) String busqueda) {
        return ResponseEntity.ok(GenericResponse.exito("Ocupaciones consultadas",
                catalogoService.consultarOcupaciones(busqueda)));
    }
}
