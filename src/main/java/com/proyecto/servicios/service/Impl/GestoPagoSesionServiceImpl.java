package com.proyecto.servicios.service.Impl;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.proyecto.servicios.entity.gestopago.GestoPagoRefreshToken;
import com.proyecto.servicios.entity.gestopago.GestoPagoSesion;
import com.proyecto.servicios.exception.GestoPagoCredencialesInvalidasException;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoRefreshTokenRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoSesionRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoTokenRevocadoRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoUsuarioRepository;
import com.proyecto.servicios.security.GestoPagoJwtService;
import com.proyecto.servicios.security.GestoPagoRefreshSeguro;
import com.proyecto.servicios.service.GestoPagoSesionService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GestoPagoSesionServiceImpl implements GestoPagoSesionService {
    private static final Duration VIGENCIA_SESION = Duration.ofDays(7);

    private final GestoPagoJwtService jwtService;
    private final GestoPagoTokenRevocadoRepository tokensRevocados;
    private final GestoPagoSesionRepository sesiones;
    private final GestoPagoRefreshTokenRepository refreshTokens;
    private final GestoPagoUsuarioRepository usuarios;
    private final GestoPagoRefreshSeguro refreshSeguro;

    @Override
    @Transactional(transactionManager = "sfTransactionManager")
    public GestoPagoLoginResponse abrir(Integer usuarioId) {
        Instant ahora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        sesiones.eliminarExpiradas(ahora);
        var sesion = sesiones.saveAndFlush(new GestoPagoSesion(usuarioId, ahora.plus(VIGENCIA_SESION)));
        return emitirTokens(sesion);
    }

    @Override
    @Transactional(transactionManager = "sfTransactionManager",
            noRollbackFor = GestoPagoCredencialesInvalidasException.class)
    public GestoPagoLoginResponse renovar(String refreshToken) {
        String huella = refreshSeguro.huella(refreshToken);
        var sesionId = refreshTokens.buscarSesion(huella)
                .orElseThrow(GestoPagoCredencialesInvalidasException::new);
        var sesion = sesiones.findByIdParaActualizar(sesionId)
                .orElseThrow(GestoPagoCredencialesInvalidasException::new);
        var refresh = refreshTokens.findById(huella)
                .orElseThrow(GestoPagoCredencialesInvalidasException::new);
        if (!sesion.estaVigente(Instant.now())) {
            throw new GestoPagoCredencialesInvalidasException();
        }
        if (refresh.isConsumido()) {
            sesion.revocar();
            throw new GestoPagoCredencialesInvalidasException();
        }
        var usuario = usuarios.findById(sesion.getUsuarioId())
                .orElseThrow(GestoPagoCredencialesInvalidasException::new);
        if (!usuario.permiteAcceso()) {
            sesion.revocar();
            throw new GestoPagoCredencialesInvalidasException();
        }
        refresh.consumir();
        return emitirTokens(sesion);
    }

    @Override
    @Transactional(transactionManager = "sfTransactionManager", readOnly = true)
    public Integer validar(String token) {
        var validado = jwtService.verificarSesion(token);
        if (tokensRevocados.existsById(validado.id())) {
            throw new GestoPagoCredencialesInvalidasException();
        }
        if (validado.sesionId() != null) {
            sesiones.findById(validado.sesionId())
                    .filter(sesion -> sesion.getUsuarioId().equals(validado.usuarioId())
                            && sesion.estaVigente(Instant.now()))
                    .orElseThrow(GestoPagoCredencialesInvalidasException::new);
        }
        return validado.usuarioId();
    }

    @Override
    @Transactional(transactionManager = "sfTransactionManager")
    public void cerrar(String token) {
        var validado = jwtService.verificarSesion(token);
        if (validado.sesionId() != null) {
            sesiones.findByIdParaActualizar(validado.sesionId()).ifPresent(GestoPagoSesion::revocar);
        }
        tokensRevocados.eliminarExpirados(Instant.now());
        tokensRevocados.revocar(validado.id(), validado.expiraEn());
    }

    private GestoPagoLoginResponse emitirTokens(GestoPagoSesion sesion) {
        String refresh = refreshSeguro.generar();
        refreshTokens.save(new GestoPagoRefreshToken(refreshSeguro.huella(refresh), sesion.getId()));
        var acceso = jwtService.generar(sesion.getUsuarioId(), sesion.getId());
        return new GestoPagoLoginResponse(acceso.token(), acceso.expiraEn(), refresh, sesion.getExpiraEn());
    }
}
