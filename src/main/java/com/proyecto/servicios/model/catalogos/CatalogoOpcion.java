package com.proyecto.servicios.model.catalogos;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CatalogoOpcion(String id, String nombre, String codigo, String descripcion) {
}
