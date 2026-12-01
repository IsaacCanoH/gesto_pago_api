package com.proyecto.servicios.service;

import com.proyecto.servicios.model.catalogos.CatalogoCodigoPostal;

public interface GestoPagoCodigoPostalService {
    CatalogoCodigoPostal consultar(String codigoPostal);
}
