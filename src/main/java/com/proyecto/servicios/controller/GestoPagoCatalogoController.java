package com.proyecto.servicios.controller;

import java.util.List;

import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.catalogos.CatalogoEstado;
import com.proyecto.servicios.model.catalogos.CatalogoMunicipio;
import com.proyecto.servicios.model.catalogos.CatalogoNacionalidad;
import com.proyecto.servicios.model.catalogos.CatalogoOpcion;
import com.proyecto.servicios.service.GestoPagoCatalogoService;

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

    @GetMapping("/paises")
    @Operation(summary = "Consultar países y territorios")
    public ResponseEntity<GenericResponse<List<CatalogoOpcion>>> consultarPaises(
            @RequestParam(required = false) String busqueda) {
        return ResponseEntity.ok(GenericResponse.exito("Países consultados",
                catalogoService.consultarPaises(busqueda)));
    }

    @GetMapping("/paises/{idPais}/estados")
    @Operation(summary = "Consultar estados o divisiones de primer nivel por país")
    public ResponseEntity<GenericResponse<List<CatalogoEstado>>> consultarEstados(
            @PathVariable String idPais, @RequestParam(required = false) String busqueda) {
        return ResponseEntity.ok(GenericResponse.exito("Estados consultados",
                catalogoService.consultarEstados(idPais, busqueda)));
    }

    @GetMapping("/estados/{idEstado}/municipios")
    @Operation(summary = "Consultar municipios disponibles por estado")
    public ResponseEntity<GenericResponse<List<CatalogoMunicipio>>> consultarMunicipios(
            @PathVariable String idEstado, @RequestParam(required = false) String busqueda) {
        return ResponseEntity.ok(GenericResponse.exito("Municipios consultados",
                catalogoService.consultarMunicipios(idEstado, busqueda)));
    }

    @GetMapping("/nacionalidades")
    @Operation(summary = "Consultar nacionalidades disponibles en español")
    public ResponseEntity<GenericResponse<List<CatalogoNacionalidad>>> consultarNacionalidades(
            @RequestParam(required = false) String busqueda) {
        return ResponseEntity.ok(GenericResponse.exito("Nacionalidades consultadas",
                catalogoService.consultarNacionalidades(busqueda)));
    }

    @GetMapping("/ocupaciones")
    @Operation(summary = "Consultar ocupaciones del SINCO")
    public ResponseEntity<GenericResponse<List<CatalogoOpcion>>> consultarOcupaciones(
            @RequestParam(required = false) String busqueda) {
        return ResponseEntity.ok(GenericResponse.exito("Ocupaciones consultadas",
                catalogoService.consultarOcupaciones(busqueda)));
    }
}
