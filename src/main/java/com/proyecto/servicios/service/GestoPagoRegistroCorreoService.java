package com.proyecto.servicios.service;

import com.proyecto.servicios.client.BrevoCorreoClient;
import com.proyecto.servicios.config.GestoPagoCorreoProperties;
import com.proyecto.servicios.entity.gestopago.GestoPagoVerificacionRegistro;
import com.proyecto.servicios.exception.*;
import com.proyecto.servicios.model.gestopago.*;
import com.proyecto.servicios.repositorys.gestopago.*;
import com.proyecto.servicios.security.GestoPagoCodigoLoginSeguro;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GestoPagoRegistroCorreoService {
    private final GestoPagoVerificacionRegistroRepository verificaciones;
    private final GestoPagoUsuarioRepository usuarios;
    private final GestoPagoCorreoProperties properties;
    private final BrevoCorreoClient brevo;
    private final GestoPagoRegistroCorreoRenderer renderer;
    private final PasswordEncoder passwordEncoder;
    private final GestoPagoCodigoLoginSeguro codigos;

    @Transactional(transactionManager = "sfTransactionManager")
    public GestoPagoRegistroCorreoResponse solicitar(String valor) {
        String correo = normalizar(valor);
        if (!properties.configurado()) throw GestoPagoVerificacionException.correoNoDisponible();
        if (usuarios.existsByCorreoIgnoreCase(correo)) throw new GestoPagoCorreoDuplicadoException();
        verificaciones.asegurar(correo, UUID.randomUUID());
        var verificacion = verificaciones.bloquear(correo).orElseThrow();
        Instant ahora = Instant.now();
        if (verificacion.getEnviadoEn().plusSeconds(60).isAfter(ahora)) throw GestoPagoVerificacionException.limite();
        String codigo = codigos.generar();
        UUID id = UUID.randomUUID();
        verificacion.setIdVerificacion(id);
        verificacion.setCodigoHash(passwordEncoder.encode(codigo));
        verificacion.setEnviadoEn(ahora);
        verificacion.setExpiraEn(ahora.plus(Duration.ofMinutes(5)));
        verificacion.setVerificadoHasta(null);
        verificacion.setIntentos(0);
        verificacion.setConsumido(false);
        try {
            var respuesta = brevo.enviar(properties.getApiKey(), new BrevoCorreoRequest(
                    new BrevoCorreoRequest.Remitente(properties.getSenderEmail(), properties.getSenderName()),
                    List.of(new BrevoCorreoRequest.Destinatario(correo)), "Verifica tu correo - Gesto Pago",
                    renderer.crear(codigo), "Tu código de verificación es " + codigo + ". Vence en cinco minutos.",
                    Map.of("idempotencyKey", id.toString())));
            if (respuesta == null || respuesta.messageId() == null || respuesta.messageId().isBlank()) {
                throw GestoPagoVerificacionException.correoNoDisponible();
            }
        } catch (feign.FeignException exception) {
            throw GestoPagoVerificacionException.correoNoDisponible();
        }
        return new GestoPagoRegistroCorreoResponse(id, verificacion.getExpiraEn(), ahora.plusSeconds(60));
    }

    @Transactional(transactionManager = "sfTransactionManager", noRollbackFor = GestoPagoVerificacionException.class)
    public Instant confirmar(UUID id, String codigo) {
        var verificacion = buscar(id);
        Instant ahora = Instant.now();
        if (verificacion.isConsumido() || verificacion.getVerificadoHasta() != null
                || !verificacion.getExpiraEn().isAfter(ahora) || verificacion.getIntentos() >= 5) {
            throw GestoPagoVerificacionException.codigoInvalido();
        }
        if (codigo == null || !codigo.matches("[0-9]{6}") || !passwordEncoder.matches(codigo, verificacion.getCodigoHash())) {
            verificacion.setIntentos(verificacion.getIntentos() + 1);
            throw GestoPagoVerificacionException.codigoInvalido();
        }
        verificacion.setCodigoHash(null);
        verificacion.setVerificadoHasta(ahora.plus(Duration.ofMinutes(30)));
        return verificacion.getVerificadoHasta();
    }

    @Transactional(transactionManager = "sfTransactionManager")
    public void consumir(String correo, UUID id) {
        GestoPagoVerificacionRegistro verificacion;
        try {
            verificacion = buscar(id);
        } catch (GestoPagoVerificacionException exception) {
            throw new GestoPagoClienteInvalidoException("Verifica tu correo antes de completar el registro");
        }
        if (!normalizar(correo).equals(verificacion.getCorreo()) || verificacion.isConsumido()
                || verificacion.getVerificadoHasta() == null || !verificacion.getVerificadoHasta().isAfter(Instant.now())) {
            throw new GestoPagoClienteInvalidoException("Verifica tu correo antes de completar el registro");
        }
        verificacion.setConsumido(true);
        verificacion.setCodigoHash(null);
    }

    private GestoPagoVerificacionRegistro buscar(UUID id) {
        if (id == null) throw GestoPagoVerificacionException.codigoInvalido();
        String correo = verificaciones.buscarCorreo(id).orElseThrow(GestoPagoVerificacionException::codigoInvalido);
        return verificaciones.bloquear(correo).filter(v -> id.equals(v.getIdVerificacion()))
                .orElseThrow(GestoPagoVerificacionException::codigoInvalido);
    }

    private String normalizar(String valor) {
        if (valor == null || valor.length() > 100) throw new GestoPagoClienteInvalidoException("Ingresa un correo de Gmail válido");
        String correo = valor.strip().toLowerCase(Locale.ROOT);
        if (!correo.matches("[^@\\s]+@gmail\\.com")) throw new GestoPagoClienteInvalidoException("Ingresa un correo de Gmail válido");
        return correo;
    }
}
