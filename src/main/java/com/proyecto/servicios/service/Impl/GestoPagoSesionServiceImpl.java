package com.proyecto.servicios.service.Impl;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.proyecto.servicios.entity.gestopago.GestoPagoReemplazoSesion;
import com.proyecto.servicios.entity.gestopago.GestoPagoRefreshToken;
import com.proyecto.servicios.entity.gestopago.GestoPagoSesion;
import com.proyecto.servicios.exception.GestoPagoCredencialesInvalidasException;
import com.proyecto.servicios.exception.GestoPagoSesionActivaException;
import com.proyecto.servicios.exception.GestoPagoSesionSustituidaException;
import com.proyecto.servicios.exception.GestoPagoUsuarioInactivoException;
import com.proyecto.servicios.exception.GestoPagoVerificacionException;
import com.proyecto.servicios.model.gestopago.GestoPagoConflictoSesion;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoPlataforma;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoReemplazoSesionRepository;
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
    private final GestoPagoReemplazoSesionRepository reemplazos;

    @Override
    @Transactional(transactionManager = "sfTransactionManager", noRollbackFor = GestoPagoSesionActivaException.class)
    public GestoPagoLoginResponse abrir(Integer usuarioId) {
        return abrir(usuarioId, GestoPagoPlataforma.DESCONOCIDA);
    }

    @Override
    @Transactional(transactionManager = "sfTransactionManager", noRollbackFor = GestoPagoSesionActivaException.class)
    public GestoPagoLoginResponse abrir(Integer usuarioId, GestoPagoPlataforma plataforma) {
        return abrir(usuarioId, plataforma, null);
    }

    @Override
    @Transactional(transactionManager = "sfTransactionManager", noRollbackFor = GestoPagoSesionActivaException.class)
    public GestoPagoLoginResponse abrir(Integer usuarioId, GestoPagoPlataforma plataforma, String pinComprasHash) {
        bloquearUsuario(usuarioId);
        Instant ahora = Instant.now();
        var activas = sesiones.buscarNoRevocadas(usuarioId);
        for (var sesion : activas) {
            if (!sesion.estaVigente(ahora)) sesion.revocar();
        }
        sesiones.flush();
        var activa = activas.stream().filter(sesion -> sesion.estaVigente(ahora)).findFirst();
        if (activa.isPresent()) {
            String confirmacion = refreshSeguro.generar();
            Instant expira = ahora.plus(Duration.ofMinutes(2));
            var permiso = new GestoPagoReemplazoSesion(usuarioId, refreshSeguro.huella(confirmacion),
                    activa.get().getId(), plataforma, expira);
            permiso.establecerPinCompras(pinComprasHash);
            reemplazos.saveAndFlush(permiso);
            throw new GestoPagoSesionActivaException(new GestoPagoConflictoSesion(
                    confirmacion, expira, activa.get().getPlataforma()));
        }
        reemplazos.findById(usuarioId).ifPresent(GestoPagoReemplazoSesion::consumir);
        return crearSesion(usuarioId, plataforma, pinComprasHash);
    }

    @Override
    @Transactional(transactionManager = "sfTransactionManager")
    public GestoPagoLoginResponse reemplazar(String confirmacion) {
        var permiso = permisoVigente(confirmacion);
        var activas = sesiones.buscarNoRevocadas(permiso.getUsuarioId());
        if (activas.stream().anyMatch(sesion -> sesion.estaVigente(Instant.now())
                && !sesion.getId().equals(permiso.getSesionAnterior()))) {
            throw GestoPagoVerificacionException.codigoInvalido();
        }
        for (var sesion : activas) {
            if (sesion.getId().equals(permiso.getSesionAnterior())) sesion.sustituir();
            else if (!sesion.estaVigente(Instant.now())) sesion.revocar();
        }
        sesiones.flush();
        String pinComprasHash = permiso.getPinComprasHash();
        permiso.consumir();
        return crearSesion(permiso.getUsuarioId(), permiso.getPlataforma(), pinComprasHash);
    }

    @Override
    @Transactional(transactionManager = "sfTransactionManager")
    public void cancelarReemplazo(String confirmacion) {
        permisoVigente(confirmacion).consumir();
    }

    private GestoPagoReemplazoSesion permisoVigente(String confirmacion) {
        String huella = refreshSeguro.huella(confirmacion);
        Integer usuarioId = reemplazos.buscarUsuarioPorHuella(huella)
                .orElseThrow(GestoPagoVerificacionException::codigoInvalido);
        bloquearUsuario(usuarioId);
        return reemplazos.findById(usuarioId)
                .filter(permiso -> permiso.getHuella().equals(huella) && permiso.estaVigente(Instant.now()))
                .orElseThrow(GestoPagoVerificacionException::codigoInvalido);
    }

    private void bloquearUsuario(Integer usuarioId) {
        var usuario = usuarios.findByIdParaVerificacion(usuarioId)
                .orElseThrow(GestoPagoCredencialesInvalidasException::new);
        if (!usuario.permiteAcceso()) throw new GestoPagoUsuarioInactivoException();
    }

    private GestoPagoLoginResponse crearSesion(Integer usuarioId, GestoPagoPlataforma plataforma, String pinComprasHash) {
        Instant expira = Instant.now().truncatedTo(ChronoUnit.SECONDS).plus(VIGENCIA_SESION);
        var sesion = new GestoPagoSesion(usuarioId, expira, plataforma);
        sesion.establecerPinCompras(pinComprasHash);
        return emitirTokens(sesiones.saveAndFlush(sesion));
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
        if (sesion.isSustituida()) throw new GestoPagoSesionSustituidaException();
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
        if (validado.sesionId() == null) throw new GestoPagoCredencialesInvalidasException();
        var sesion = sesiones.findById(validado.sesionId())
                .filter(actual -> actual.getUsuarioId().equals(validado.usuarioId()))
                .orElseThrow(GestoPagoCredencialesInvalidasException::new);
        if (sesion.isSustituida()) throw new GestoPagoSesionSustituidaException();
        if (!sesion.estaVigente(Instant.now())) throw new GestoPagoCredencialesInvalidasException();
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
