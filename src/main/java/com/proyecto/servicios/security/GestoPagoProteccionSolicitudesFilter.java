package com.proyecto.servicios.security;

import java.io.IOException;
import java.util.Set;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class GestoPagoProteccionSolicitudesFilter extends OncePerRequestFilter {
    private static final Set<String> SENSIBLES = Set.of("/pagos", "/usuarios/password", "/clientes/desactivar",
            "/cuentas/desactivar", "/cuentas/cancelar");
    private final boolean porCuenta;
    private final GestoPagoLimiteSolicitudes limites;
    private final GestoPagoOrigenSolicitud origen;
    private final GestoPagoSecurityErrorWriter errores;

    public GestoPagoProteccionSolicitudesFilter(GestoPagoLimiteSolicitudes limites,
            GestoPagoOrigenSolicitud origen, GestoPagoSecurityErrorWriter errores, boolean porCuenta) {
        this.porCuenta = porCuenta;
        this.limites = limites;
        this.origen = origen;
        this.errores = errores;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return "OPTIONS".equals(request.getMethod()) || "/actuator/health".equals(path) || "/error".equals(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!origen.transportePermitido(request)) {
            errores.escribir(response, HttpStatus.FORBIDDEN, "Se requiere una conexión HTTPS segura", "HTTPS_REQUERIDO");
            return;
        }
        String ip = origen.direccion(request);
        String grupo = grupo(path, request.getMethod());
        try {
            if (!porCuenta && !permitir(response, "ip", ip, 180, 60)) return;
            if (!porCuenta && !"consulta".equals(grupo) && !permitir(response, grupo + ":ip", ip,
                    ("registro".equals(grupo) || "correo-registro".equals(grupo)) ? 5 : "login".equals(grupo) ? 15 : 30, 60)) return;
            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (porCuenta && auth != null && auth.getPrincipal() instanceof GestoPagoPrincipal principal) {
                if (!permitir(response, "usuario", principal.usuarioId().toString(), 120, 60)) return;
                if ((SENSIBLES.contains(path) || ("/clientes".equals(path) && !"POST".equals(request.getMethod()))) && !permitir(response, "operacion-sensible",
                        principal.usuarioId().toString(), 10, 60)) return;
            }
        } catch (DataAccessException exception) {
            errores.escribir(response, HttpStatus.SERVICE_UNAVAILABLE,
                    "No fue posible verificar los límites. Intenta más tarde");
            return;
        }
        HttpServletRequest protegida = request;
        if (!porCuenta && request.getContentType() != null && request.getContentType().startsWith("application/json")) {
            if (request.getContentLengthLong() > 32768) {
                errores.escribir(response, HttpStatus.PAYLOAD_TOO_LARGE, "La solicitud supera el tamaño permitido");
                return;
            }
            byte[] contenido = request.getInputStream().readNBytes(32769);
            if (contenido.length > 32768) {
                errores.escribir(response, HttpStatus.PAYLOAD_TOO_LARGE, "La solicitud supera el tamaño permitido");
                return;
            }
            protegida = new GestoPagoJsonRequest(request, contenido);
        }
        chain.doFilter(protegida, response);
        if (!porCuenta && (!"consulta".equals(grupo) || response.getStatus() >= 400)) {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            Integer usuario = auth != null && auth.getPrincipal() instanceof GestoPagoPrincipal p ? p.usuarioId() : null;
            log.info("seguridad evento={} usuario={} origen={} estado={}", grupo, usuario,
                    GestoPagoLimiteSolicitudes.huella(ip).substring(0, 16), response.getStatus());
        }
    }

    private boolean permitir(HttpServletResponse response, String operacion, String sujeto, int maximo, int segundos)
            throws IOException {
        var resultado = limites.consumir(operacion, sujeto, maximo, segundos);
        if (resultado.permitido()) return true;
        if (resultado.primerBloqueo()) log.warn("seguridad evento=limite_superado operacion={} sujeto={}",
                operacion, GestoPagoLimiteSolicitudes.huella(sujeto).substring(0, 16));
        response.setHeader("Retry-After", Long.toString(resultado.reintentarEn()));
        errores.escribir(response, HttpStatus.TOO_MANY_REQUESTS,
                "Demasiadas solicitudes. Espera antes de intentar de nuevo", "LIMITE_SOLICITUDES");
        return false;
    }

    private String grupo(String path, String metodo) {
        if ("/clientes/registro/correo/solicitar".equals(path)) return "correo-registro";
        if ("/clientes/registro/correo/confirmar".equals(path)) return "verificacion";
        if ("/clientes/registro/disponibilidad".equals(path)) return "disponibilidad";
        if ("/auth/login".equals(path) || "/auth/totp/login".equals(path)) return "login";
        if ("/clientes".equals(path) && "POST".equals(metodo)) return "registro";
        if (path.startsWith("/auth/2fa/")) return "verificacion";
        if (path.startsWith("/auth/")) return "sesion";
        if (SENSIBLES.contains(path) || ("/clientes".equals(path) && !"POST".equals(metodo))) return "operacion-sensible";
        if ("/pagos/consultar".equals(path)) return "estado-pago";
        return "consulta";
    }
}
