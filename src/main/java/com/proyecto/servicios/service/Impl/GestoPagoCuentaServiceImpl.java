package com.proyecto.servicios.service.Impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.proyecto.servicios.entity.gestopago.GestoPagoCuenta;
import com.proyecto.servicios.entity.gestopago.GestoPagoUsuario;
import com.proyecto.servicios.exception.GestoPagoAccesoDenegadoException;
import com.proyecto.servicios.exception.GestoPagoCuentaNoCancelableException;
import com.proyecto.servicios.exception.GestoPagoCuentaNoEncontradaException;
import com.proyecto.servicios.exception.GestoPagoUsuarioNoEncontradoException;
import com.proyecto.servicios.mapper.GestoPagoClienteMapper;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaBusquedaRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaConsultaResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaGestionResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaPropiaResponse;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoCuentaRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoUsuarioRepository;
import com.proyecto.servicios.security.GestoPagoPropiedadCliente;
import com.proyecto.servicios.service.GestoPagoCuentaService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GestoPagoCuentaServiceImpl implements GestoPagoCuentaService {

    private final GestoPagoCuentaRepository cuentaRepository;
    private final GestoPagoUsuarioRepository usuarioRepository;
    private final GestoPagoClienteMapper clienteMapper;

    @Override
    @Transactional(transactionManager = "sfTransactionManager", readOnly = true)
    public List<GestoPagoCuentaPropiaResponse> consultarCuentasPropias(Integer usuarioId) {
        GestoPagoUsuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(GestoPagoUsuarioNoEncontradoException::new);
        return cuentaRepository.findByCliente_IdAndEstatusOrderByIdAsc(usuario.getCliente().getId(), "ACTIVA")
                .stream()
                .map(cuenta -> new GestoPagoCuentaPropiaResponse(
                        cuenta.getId(), ultimosDigitos(cuenta.getNumeroCuenta())))
                .filter(cuenta -> cuenta.ultimosDigitos() != null)
                .toList();
    }

    @Override
    @Transactional(transactionManager = "sfTransactionManager", readOnly = true)
    public List<GestoPagoCuentaGestionResponse> consultarCuentasParaGestion(Integer usuarioId) {
        GestoPagoUsuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(GestoPagoUsuarioNoEncontradoException::new);
        return cuentaRepository.findByCliente_IdOrderByIdAsc(usuario.getCliente().getId()).stream()
                .map(cuenta -> new GestoPagoCuentaGestionResponse(cuenta.getId(),
                        ultimosDigitos(cuenta.getNumeroCuenta()), cuenta.getSaldo(), cuenta.getEstatus()))
                .toList();
    }

    private static String ultimosDigitos(String numero) {
        return numero != null && numero.matches("[0-9]{20}") ? numero.substring(16) : null;
    }

    @Override
    @Transactional(transactionManager = "sfTransactionManager", readOnly = true)
    public Page<GestoPagoCuentaConsultaResponse> buscarCuentas(GestoPagoCuentaBusquedaRequest request, Integer usuarioId) {
        Integer clienteId = GestoPagoPropiedadCliente.obtenerId(usuarioRepository, usuarioId);
        Specification<GestoPagoCuenta> filtro = (cuenta, query, cb) -> {
            var condiciones = new ArrayList<Predicate>();
            condiciones.add(cb.equal(cuenta.get("cliente").get("id"), clienteId));
            if (request.getNumeroCuenta() != null) {
                condiciones.add(cb.equal(cuenta.get("numeroCuenta"), request.getNumeroCuenta()));
            }
            if (Boolean.TRUE.equals(request.getSoloActivas())) {
                condiciones.add(cb.equal(cuenta.get("estatus"), "ACTIVA"));
                condiciones.add(cb.isTrue(cuenta.get("cliente").get("activa")));
            }
            return cb.and(condiciones.toArray(Predicate[]::new));
        };
        Page<GestoPagoCuentaConsultaResponse> resultados = cuentaRepository.findAll(filtro, PageRequest.of(
                        request.getPagina(), request.getTamanio(), Sort.by("id").ascending()))
                .map(clienteMapper::toConsultaCuenta);
        if (request.getNumeroCuenta() != null && resultados.getTotalElements() == 0) {
            throw new GestoPagoCuentaNoEncontradaException();
        }
        return resultados;
    }

    @Override
    @Transactional(transactionManager = "sfTransactionManager")
    public void desactivarCuentaPorId(Integer idCuenta, Integer usuarioId) {
        GestoPagoUsuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(GestoPagoUsuarioNoEncontradoException::new);
        GestoPagoCuenta cuenta = cuentaRepository.findByIdParaRetener(idCuenta, usuario.getCliente().getId())
                .orElseThrow(GestoPagoCuentaNoEncontradaException::new);
        desactivarCuenta(cuenta);
    }

    @Override
    @Transactional(transactionManager = "sfTransactionManager")
    public void cancelarCuenta(String numeroCuenta, Integer usuarioId) {
        GestoPagoCuenta cuenta = cuentaRepository.findByNumeroCuentaParaRetener(numeroCuenta)
                .orElseThrow(GestoPagoCuentaNoEncontradaException::new);
        GestoPagoUsuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(GestoPagoUsuarioNoEncontradoException::new);

        if (!cuenta.getCliente().getId().equals(usuario.getCliente().getId())) {
            throw new GestoPagoAccesoDenegadoException("No puedes cancelar una cuenta de otro cliente");
        }
        desactivarCuenta(cuenta);
    }

    private void desactivarCuenta(GestoPagoCuenta cuenta) {
        if ("INACTIVA".equals(cuenta.getEstatus())) {
            return;
        }
        if (cuenta.getSaldo().compareTo(BigDecimal.ZERO) != 0
                || cuenta.getSaldoRetenido().compareTo(BigDecimal.ZERO) != 0) {
            throw new GestoPagoCuentaNoCancelableException();
        }

        cuenta.setEstatus("INACTIVA");
    }
}
