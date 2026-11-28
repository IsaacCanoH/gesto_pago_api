package com.proyecto.servicios.service;

import java.util.List;

import com.proyecto.servicios.model.catalogos.CatalogoEstado;
import com.proyecto.servicios.model.catalogos.CatalogoMunicipio;
import com.proyecto.servicios.model.catalogos.CatalogoNacionalidad;
import com.proyecto.servicios.model.catalogos.CatalogoOpcion;

public interface GestoPagoCatalogoService {
    List<CatalogoOpcion> consultarPaises(String busqueda);

    List<CatalogoEstado> consultarEstados(String idPais, String busqueda);

    List<CatalogoMunicipio> consultarMunicipios(String idEstado, String busqueda);

    List<CatalogoNacionalidad> consultarNacionalidades(String busqueda);

    List<CatalogoOpcion> consultarOcupaciones(String busqueda);
}
