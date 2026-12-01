package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.exception.GestoPagoCatalogoNoEncontradoException;
import com.proyecto.servicios.exception.GestoPagoClienteInvalidoException;
import com.proyecto.servicios.exception.GestoPagoCodigoPostalNoDisponibleException;
import com.proyecto.servicios.model.catalogos.CatalogoCodigoPostal;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoCodigoPostalRepository;
import com.proyecto.servicios.service.GestoPagoCodigoPostalService;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GestoPagoCodigoPostalServiceImpl implements GestoPagoCodigoPostalService {
    private final GestoPagoCodigoPostalRepository repository;

    public GestoPagoCodigoPostalServiceImpl(GestoPagoCodigoPostalRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogoCodigoPostal consultar(String codigoPostal) {
        if (codigoPostal == null || !codigoPostal.matches("[0-9]{5}")) {
            throw new GestoPagoClienteInvalidoException("El código postal debe tener exactamente 5 dígitos");
        }
        try {
            var registros = repository.findByCodigoPostalOrderByColoniaAsc(codigoPostal);
            if (registros.isEmpty()) {
                throw new GestoPagoCatalogoNoEncontradoException("No encontramos ese código postal en México");
            }
            var primero = registros.get(0);
            var colonias = registros.stream()
                    .map(registro -> new CatalogoCodigoPostal.Colonia(registro.getColonia(), ""))
                    .distinct().toList();
            return new CatalogoCodigoPostal(codigoPostal, "México", primero.getEstado(),
                    primero.getMunicipio(), colonias);
        } catch (DataAccessException exception) {
            throw new GestoPagoCodigoPostalNoDisponibleException();
        }
    }
}
