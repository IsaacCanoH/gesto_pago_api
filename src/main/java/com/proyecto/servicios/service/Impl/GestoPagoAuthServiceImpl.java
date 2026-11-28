package com.proyecto.servicios.service.Impl;

import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.proyecto.servicios.entity.gestopago.GestoPagoUsuario;
import com.proyecto.servicios.exception.GestoPagoCredencialesInvalidasException;
import com.proyecto.servicios.exception.GestoPagoUsuarioInactivoException;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoUsuarioRepository;
import com.proyecto.servicios.model.gestopago.GestoPagoVerificacionPendiente;
import com.proyecto.servicios.security.GestoPagoPrincipal;
import com.proyecto.servicios.service.GestoPagoAuthService;
import com.proyecto.servicios.service.GestoPagoTotpService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GestoPagoAuthServiceImpl implements GestoPagoAuthService {
    private final GestoPagoUsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final GestoPagoVerificacionLoginService verificacionLogin;
    private final GestoPagoTotpService totp;

    @Override
    public GestoPagoVerificacionPendiente iniciarSesion(GestoPagoLoginRequest request) {
        return verificacionLogin.iniciar(validarCredenciales(request).getId());
    }

    @Override
    public GestoPagoVerificacionPendiente iniciarSesionTotp(GestoPagoLoginRequest request) {
        return totp.iniciar(validarCredenciales(request).getId());
    }

    private GestoPagoUsuario validarCredenciales(GestoPagoLoginRequest request) {
        GestoPagoUsuario usuario = usuarioRepository.findByCorreoIgnoreCase(request.correo())
                .orElseThrow(GestoPagoCredencialesInvalidasException::new);

        if (!passwordEncoder.matches(request.contrasena(), usuario.getPasswordHash())) {
            throw new GestoPagoCredencialesInvalidasException();
        }
        validarActivo(usuario);

        return usuario;
    }

    @Override
    public GestoPagoLoginResponse verificarCodigo(UUID idVerificacion, String codigo) {
        return totp.tieneVerificacion(idVerificacion)
                ? totp.verificar(idVerificacion, codigo)
                : verificacionLogin.verificar(idVerificacion, codigo);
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
