package com.proyecto.servicios.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.HexFormat;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.proyecto.servicios.exception.GestoPagoCredencialesInvalidasException;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;

@Service
public class GestoPagoJwtService {
    private static final String ISSUER = "gestopago-api";

    private final Algorithm algorithm;
    private final JWTVerifier verifier;
    private final Duration vigencia;

    public GestoPagoJwtService(
            @Value("${gestopago.jwt.secret}") String secreto,
            @Value("${gestopago.jwt.expiration-minutes:10}") long minutosVigencia) {
        if (secreto == null || secreto.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "GESTOPAGO_JWT_SECRET debe contener al menos 32 bytes y configurarse fuera del código");
        }
        if (minutosVigencia < 1 || minutosVigencia > 1440) {
            throw new IllegalStateException("La vigencia JWT debe estar entre 1 y 1440 minutos");
        }

        algorithm = Algorithm.HMAC256(secreto);
        verifier = JWT.require(algorithm).withIssuer(ISSUER).build();
        vigencia = Duration.ofMinutes(minutosVigencia);
    }

    public GestoPagoLoginResponse generar(Integer usuarioId) {
        return generar(usuarioId, null);
    }

    public GestoPagoLoginResponse generar(Integer usuarioId, UUID sesionId) {
        Instant ahora = Instant.now();
        Instant expiracion = ahora.plus(vigencia);
        var builder = JWT.create()
                .withIssuer(ISSUER)
                .withSubject(usuarioId.toString())
                .withJWTId(UUID.randomUUID().toString())
                .withIssuedAt(Date.from(ahora))
                .withExpiresAt(Date.from(expiracion));
        if (sesionId != null) {
            builder.withClaim("sid", sesionId.toString());
        }
        String token = builder.sign(algorithm);

        return new GestoPagoLoginResponse(token, expiracion);
    }

    public Integer verificar(String token) {
        return verificarSesion(token).usuarioId();
    }

    public GestoPagoTokenValidado verificarSesion(String token) {
        try {
            DecodedJWT jwt = verifier.verify(token);
            if (jwt.getExpiresAt() == null || jwt.getSubject() == null) {
                throw new GestoPagoCredencialesInvalidasException();
            }
            Integer usuarioId = Integer.valueOf(jwt.getSubject());
            if (usuarioId <= 0) {
                throw new GestoPagoCredencialesInvalidasException();
            }
            String id = jwt.getId() == null ? identificarTokenAnterior(token) : UUID.fromString(jwt.getId()).toString();
            String sid = jwt.getClaim("sid").asString();
            return new GestoPagoTokenValidado(usuarioId, id, jwt.getExpiresAt().toInstant(),
                    sid == null ? null : UUID.fromString(sid));
        } catch (JWTVerificationException | IllegalArgumentException exception) {
            throw new GestoPagoCredencialesInvalidasException();
        }
    }

    private String identificarTokenAnterior(String token) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return "legacy-" + HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("No fue posible identificar el token", exception);
        }
    }
}
