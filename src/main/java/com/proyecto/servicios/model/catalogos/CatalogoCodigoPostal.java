package com.proyecto.servicios.model.catalogos;

import java.util.List;

public record CatalogoCodigoPostal(String codigoPostal, String pais, String estado,
        String municipio, List<Colonia> colonias) {
    public CatalogoCodigoPostal {
        colonias = List.copyOf(colonias);
    }

    public record Colonia(String nombre, String ciudad) {
    }
}
