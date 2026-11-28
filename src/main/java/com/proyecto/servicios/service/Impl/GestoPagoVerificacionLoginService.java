package com.proyecto.servicios.service.Impl;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.proyecto.servicios.entity.gestopago.GestoPagoCodigoAcceso;
import com.proyecto.servicios.entity.gestopago.GestoPagoUsuario;
import com.proyecto.servicios.exception.GestoPagoSesionActivaException;
import com.proyecto.servicios.exception.GestoPagoUsuarioInactivoException;
import com.proyecto.servicios.exception.GestoPagoVerificacionException;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoPlataforma;
import com.proyecto.servicios.model.gestopago.GestoPagoVerificacionPendiente;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoCodigoAccesoRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoUsuarioRepository;
import com.proyecto.servicios.security.GestoPagoCodigoLoginSeguro;
import com.proyecto.servicios.service.GestoPagoSesionService;
import com.proyecto.servicios.service.GestoPagoTotpService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GestoPagoVerificacionLoginService {
    private static final Duration VIGENCIA = Duration.ofMinutes(5);
    private static final Duration PAUSA_ENVIO = Duration.ofMinutes(1);
    private static final int MAX_INTENTOS = 5;

    private final GestoPagoUsuarioRepository usuarios;
    private final GestoPagoCodigoAccesoRepository codigos;
    private final GestoPagoCodigoLoginSeguro codigoSeguro;
    private final GestoPagoCorreoAcceso correo;
    private final GestoPagoSesionService sesiones;
    private final GestoPagoTotpService totp;

    @Transactional(transactionManager = "sfTransactionManager")
    public GestoPagoVerificacionPendiente iniciar(Integer usuarioId) {
        GestoPagoUsuario usuario = bloquearUsuarioActivo(usuarioId);
        if (totp.estaActivado(usuarioId)) return totp.iniciar(usuarioId);
        Instant ahora = Instant.now();
        var vigente = codigos.findById(usuarioId).orElse(null);

        if (vigente != null) {
            comprobarPausa(vigente, ahora);
            if (vigente.sigueVigente(ahora)) {
                comprobarIntentos(vigente);
                return enviar(usuario, vigente, ahora);
            }
        }

        return enviar(usuario, new GestoPagoCodigoAcceso(usuarioId, ahora.plus(VIGENCIA), MAX_INTENTOS), ahora);
    }

    @Transactional(transactionManager = "sfTransactionManager")
    public GestoPagoVerificacionPendiente reenviar(UUID idVerificacion) {
        GestoPagoUsuario usuario = bloquearUsuarioDe(idVerificacion);
        Instant ahora = Instant.now();
        var codigo = obtenerVigente(usuario.getId(), idVerificacion, ahora);
        comprobarPausa(codigo, ahora);
        return enviar(usuario, codigo, ahora);
    }

    @Transactional(transactionManager = "sfTransactionManager",
            noRollbackFor = {GestoPagoVerificacionException.class, GestoPagoSesionActivaException.class})
    public GestoPagoLoginResponse verificar(UUID idVerificacion, String codigo) {
        return verificar(idVerificacion, codigo, GestoPagoPlataforma.DESCONOCIDA);
    }

    @Transactional(transactionManager = "sfTransactionManager",
            noRollbackFor = {GestoPagoVerificacionException.class, GestoPagoSesionActivaException.class})
    public GestoPagoLoginResponse verificar(UUID idVerificacion, String codigo, GestoPagoPlataforma plataforma) {
        GestoPagoUsuario usuario = bloquearUsuarioDe(idVerificacion);
        var verificacion = obtenerVigente(usuario.getId(), idVerificacion, Instant.now());

        if (!codigoSeguro.coincide(idVerificacion, codigo, verificacion.getHuella())) {
            verificacion.registrarFallo();
            throw GestoPagoVerificacionException.codigoInvalido();
        }
        verificacion.consumir();
        return sesiones.abrir(usuario.getId(), plataforma);
    }

    private GestoPagoUsuario bloquearUsuarioDe(UUID idVerificacion) {
        return bloquearUsuarioActivo(codigos.buscarUsuarioPorVerificacion(idVerificacion)
                .orElseThrow(GestoPagoVerificacionException::codigoInvalido));
    }

    private GestoPagoUsuario bloquearUsuarioActivo(Integer usuarioId) {
        var usuario = usuarios.findByIdParaVerificacion(usuarioId)
                .orElseThrow(GestoPagoVerificacionException::codigoInvalido);
        if (!usuario.permiteAcceso()) {
            throw new GestoPagoUsuarioInactivoException();
        }
        return usuario;
    }

    private GestoPagoCodigoAcceso obtenerVigente(Integer usuarioId, UUID idVerificacion, Instant ahora) {
        var codigo = codigos.findById(usuarioId)
                .filter(actual -> actual.getIdVerificacion().equals(idVerificacion) && actual.sigueVigente(ahora))
                .orElseThrow(GestoPagoVerificacionException::codigoInvalido);
        comprobarIntentos(codigo);
        return codigo;
    }

    private void comprobarPausa(GestoPagoCodigoAcceso codigo, Instant ahora) {
        if (codigo.getReenviarDesde().isAfter(ahora)) {
            throw GestoPagoVerificacionException.limite();
        }
    }

    private void comprobarIntentos(GestoPagoCodigoAcceso codigo) {
        if (codigo.getIntentosRestantes() == 0) {
            throw GestoPagoVerificacionException.limite();
        }
    }

    private GestoPagoVerificacionPendiente enviar(
            GestoPagoUsuario usuario, GestoPagoCodigoAcceso verificacion, Instant ahora) {
        UUID id = UUID.randomUUID();
        String codigo;
        do {
            codigo = codigoSeguro.generar();
        } while (codigoSeguro.coincide(verificacion.getIdVerificacion(), codigo, verificacion.getHuella()));

        verificacion.renovar(id, codigoSeguro.huella(id, codigo), ahora.plus(PAUSA_ENVIO));
        codigos.saveAndFlush(verificacion);
        correo.enviar(usuario.getCorreo(), codigo);
        return new GestoPagoVerificacionPendiente(id, verificacion.getExpiraEn(), verificacion.getReenviarDesde());
    }
}
