package com.proyecto.servicios.service;

import java.util.List;

import com.proyecto.servicios.model.catalogos.CatalogoNacionalidad;
import com.proyecto.servicios.model.catalogos.CatalogoOpcion;
import com.proyecto.servicios.model.catalogos.CatalogoPais;

public interface GestoPagoCatalogoService {
    List<CatalogoPais> consultarPaises(String busqueda);

    List<CatalogoNacionalidad> consultarNacionalidades(String busqueda);

    List<CatalogoOpcion> consultarOcupaciones(String busqueda);
}
