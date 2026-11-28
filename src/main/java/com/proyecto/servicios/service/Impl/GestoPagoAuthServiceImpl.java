package com.proyecto.servicios.service.Impl;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.proyecto.servicios.entity.gestopago.GestoPagoUsuario;
import com.proyecto.servicios.exception.GestoPagoCredencialesInvalidasException;
import com.proyecto.servicios.exception.GestoPagoLimiteSolicitudesException;
import com.proyecto.servicios.exception.GestoPagoUsuarioInactivoException;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoPlataforma;
import com.proyecto.servicios.model.gestopago.GestoPagoVerificacionPendiente;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoUsuarioRepository;
import com.proyecto.servicios.security.GestoPagoLimiteSolicitudes;
import com.proyecto.servicios.security.GestoPagoPrincipal;
import com.proyecto.servicios.service.GestoPagoAuthService;
import com.proyecto.servicios.service.GestoPagoTotpService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GestoPagoAuthServiceImpl implements GestoPagoAuthService {
    private static final String HASH_NO_REGISTRADO = new BCryptPasswordEncoder()
            .encode(UUID.randomUUID().toString());
    private final GestoPagoUsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final GestoPagoVerificacionLoginService verificacionLogin;
    private final GestoPagoTotpService totp;
    private final GestoPagoLimiteSolicitudes limites;

    @Override
    public GestoPagoVerificacionPendiente iniciarSesion(GestoPagoLoginRequest request) {
        return verificacionLogin.iniciar(validarCredenciales(request).getId());
    }

    @Override
    public GestoPagoVerificacionPendiente iniciarSesionTotp(GestoPagoLoginRequest request) {
        return totp.iniciar(validarCredenciales(request).getId());
    }

    private GestoPagoUsuario validarCredenciales(GestoPagoLoginRequest request) {
        var resultado = limites.consumir("login:cuenta", request.correo().toLowerCase(Locale.ROOT), 10, 300);
        if (!resultado.permitido()) {
            throw new GestoPagoLimiteSolicitudesException(resultado.reintentarEn());
        }
        if (request.contrasena().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new GestoPagoCredencialesInvalidasException();
        }
        var encontrado = usuarioRepository.findByCorreoIgnoreCase(request.correo());
        boolean correcta = passwordEncoder.matches(request.contrasena(),
                encontrado.map(GestoPagoUsuario::getPasswordHash).orElse(HASH_NO_REGISTRADO));
        if (!correcta || encontrado.isEmpty()) {
            throw new GestoPagoCredencialesInvalidasException();
        }
        GestoPagoUsuario usuario = encontrado.orElseThrow(GestoPagoCredencialesInvalidasException::new);
        validarActivo(usuario);
        return usuario;
    }

    @Override
    public GestoPagoLoginResponse verificarCodigo(UUID idVerificacion, String codigo) {
        return verificarCodigo(idVerificacion, codigo,
                GestoPagoPlataforma.DESCONOCIDA);
    }

    @Override
    public GestoPagoLoginResponse verificarCodigo(UUID idVerificacion, String codigo,
            GestoPagoPlataforma plataforma) {
        return totp.tieneVerificacion(idVerificacion)
                ? totp.verificar(idVerificacion, codigo, plataforma)
                : verificacionLogin.verificar(idVerificacion, codigo, plataforma);
    }

    @Override
    public GestoPagoVerificacionPendiente reenviarCodigo(UUID idVerificacion) {
        return verificacionLogin.reenviar(idVerificacion);
    }

    @Override
    @Transactional(transactionManager = "sfTransactionManager", readOnly = true)
    public GestoPagoPrincipal obtenerPrincipalActivo(Integer usuarioId) {
        GestoPagoUsuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(GestoPagoCredencialesInvalidasException::new);
        validarActivo(usuario);
        return new GestoPagoPrincipal(usuario.getId(), usuario.getCorreo());
    }

    private void validarActivo(GestoPagoUsuario usuario) {
        if (!usuario.permiteAcceso()) {
            throw new GestoPagoUsuarioInactivoException();
        }
    }
}
