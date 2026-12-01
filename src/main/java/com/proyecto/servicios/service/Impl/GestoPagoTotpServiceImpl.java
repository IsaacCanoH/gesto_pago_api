package com.proyecto.servicios.service.Impl;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import com.proyecto.servicios.entity.gestopago.GestoPagoAutenticadorTotp;
import com.proyecto.servicios.entity.gestopago.GestoPagoUsuario;
import com.proyecto.servicios.exception.GestoPagoSesionActivaException;
import com.proyecto.servicios.exception.GestoPagoUsuarioInactivoException;
import com.proyecto.servicios.exception.GestoPagoVerificacionException;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoPlataforma;
import com.proyecto.servicios.model.gestopago.GestoPagoVerificacionPendiente;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoAutenticadorTotpRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoCodigoAccesoRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoUsuarioRepository;
import com.proyecto.servicios.security.GestoPagoTotpCifrador;
import com.proyecto.servicios.security.GestoPagoTotpSeguro;
import com.proyecto.servicios.service.GestoPagoSesionService;
import com.proyecto.servicios.service.GestoPagoTotpService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GestoPagoTotpServiceImpl implements GestoPagoTotpService {
    private static final Duration CONFIGURACION = Duration.ofMinutes(10);
    private static final Duration ACCESO = Duration.ofMinutes(5);
    private final GestoPagoUsuarioRepository usuarios;
    private final GestoPagoAutenticadorTotpRepository autenticadores;
    private final GestoPagoCodigoAccesoRepository codigosCorreo;
    private final GestoPagoTotpSeguro totp;
    private final GestoPagoTotpCifrador cifrador;
    private final GestoPagoSesionService sesiones;
    private final PasswordEncoder passwordEncoder;

    @Override
    public boolean estaActivado(Integer usuarioId) {
        return autenticadores.findById(usuarioId).map(GestoPagoAutenticadorTotp::isActivado).orElse(false);
    }

    @Override
    public boolean tieneVerificacion(UUID id) {
        return autenticadores.existsByIdVerificacion(id);
    }

    @Override
    @Transactional(transactionManager = "sfTransactionManager")
    public GestoPagoVerificacionPendiente iniciar(Integer usuarioId) {
        GestoPagoUsuario usuario = bloquearUsuario(usuarioId);
        Instant ahora = Instant.now();
        var autenticador = autenticadores.findById(usuarioId).orElseGet(() ->
                new GestoPagoAutenticadorTotp(usuarioId, cifrador.cifrar(usuarioId, totp.generarSecreto()),
                        ahora.plus(CONFIGURACION)));
        comprobarBloqueo(autenticador, ahora);
        if (!autenticador.isActivado() && !autenticador.getConfiguracionExpiraEn().isAfter(ahora)) {
            autenticador.renovarConfiguracion(cifrador.cifrar(usuarioId, totp.generarSecreto()), ahora.plus(CONFIGURACION));
        }
        Instant expira = autenticador.isActivado() ? ahora.plus(ACCESO) : autenticador.getConfiguracionExpiraEn();
        autenticador.iniciarVerificacion(UUID.randomUUID(), expira);
        autenticadores.saveAndFlush(autenticador);
        String clave = autenticador.isActivado() ? null
                : totp.claveConfiguracion(cifrador.descifrar(usuarioId, autenticador.getSecretoCifrado()));
        return new GestoPagoVerificacionPendiente(autenticador.getIdVerificacion(), expira, null,
                "TOTP", !autenticador.isActivado(), clave, clave == null ? null : uri(usuario.getCorreo(), clave));
    }

    @Override
    @Transactional(transactionManager = "sfTransactionManager", noRollbackFor = {GestoPagoVerificacionException.class, GestoPagoSesionActivaException.class})
    public GestoPagoLoginResponse verificar(UUID id, String codigo) {
        return verificar(id, codigo, GestoPagoPlataforma.DESCONOCIDA);
    }

    @Override
    @Transactional(transactionManager = "sfTransactionManager",
            noRollbackFor = {GestoPagoVerificacionException.class, GestoPagoSesionActivaException.class})
    public GestoPagoLoginResponse verificar(UUID id, String codigo, GestoPagoPlataforma plataforma) {
        Integer usuarioId = autenticadores.buscarUsuarioPorVerificacion(id)
                .orElseThrow(GestoPagoVerificacionException::codigoInvalido);
        bloquearUsuario(usuarioId);
        var autenticador = autenticadores.findById(usuarioId)
                .orElseThrow(GestoPagoVerificacionException::codigoInvalido);
        Instant ahora = Instant.now();
        comprobarBloqueo(autenticador, ahora);
        if (!autenticador.verificacionVigente(id, ahora)) throw GestoPagoVerificacionException.codigoInvalido();
        byte[] secreto = cifrador.descifrar(usuarioId, autenticador.getSecretoCifrado());
        var paso = totp.verificar(secreto, codigo, ahora, autenticador.getUltimoPaso());
        if (paso.isEmpty()) {
            autenticador.registrarFallo(ahora);
            comprobarBloqueo(autenticador, ahora);
            throw GestoPagoVerificacionException.codigoInvalido();
        }
        autenticador.confirmar(paso.getAsLong());
        codigosCorreo.deleteById(usuarioId);
        return sesiones.abrir(usuarioId, plataforma, passwordEncoder.encode(codigo));
    }

    private GestoPagoUsuario bloquearUsuario(Integer usuarioId) {
        var usuario = usuarios.findByIdParaVerificacion(usuarioId)
                .orElseThrow(GestoPagoVerificacionException::codigoInvalido);
        if (!usuario.permiteAcceso()) throw new GestoPagoUsuarioInactivoException();
        return usuario;
    }

    private void comprobarBloqueo(GestoPagoAutenticadorTotp autenticador, Instant ahora) {
        if (autenticador.estaBloqueado(ahora)) throw GestoPagoVerificacionException.limite();
    }

    private String uri(String correo, String clave) {
        return "otpauth://totp/" + codificar("Gesto Pago:" + correo)
                + "?secret=" + clave + "&issuer=" + codificar("Gesto Pago")
                + "&algorithm=SHA1&digits=6&period=30";
    }

    private String codificar(String texto) {
        return URLEncoder.encode(texto, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
