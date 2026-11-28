package com.proyecto.servicios.security;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import com.proyecto.servicios.config.GestoPagoLimitesProperties;

public final class GestoPagoOrigenSolicitud {
    private final List<IpAddressMatcher> proxies;
    private final boolean requireHttps;

    public GestoPagoOrigenSolicitud(GestoPagoLimitesProperties properties) {
        requireHttps = properties.requireHttps();
        proxies = properties.trustedProxies().stream().map(IpAddressMatcher::new).toList();
    }

    public String direccion(HttpServletRequest request) {
        String actual = normalizar(request.getRemoteAddr());
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded == null || forwarded.length() > 1024 || !esProxy(actual)) return actual;
        String[] direcciones = forwarded.split(",");
        for (int i = direcciones.length - 1; i >= 0 && esProxy(actual); i--) {
            String candidato = normalizar(direcciones[i].trim());
            if ("desconocida".equals(candidato)) return normalizar(request.getRemoteAddr());
            actual = candidato;
        }
        return actual;
    }

    public boolean transportePermitido(HttpServletRequest request) {
        return !requireHttps || request.isSecure() || (esProxy(normalizar(request.getRemoteAddr()))
                && "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto")));
    }

    private boolean esProxy(String direccion) {
        return !"desconocida".equals(direccion) && proxies.stream().anyMatch(proxy -> proxy.matches(direccion));
    }

    private String normalizar(String direccion) {
        if (direccion == null || !direccion.matches("[0-9a-fA-F:.]{2,45}")) return "desconocida";
        if (!direccion.contains(":")) {
            String[] partes = direccion.split("\\.", -1);
            if (partes.length != 4) return "desconocida";
            for (String parte : partes) {
                if (!parte.matches("[0-9]{1,3}") || Integer.parseInt(parte) > 255) return "desconocida";
            }
        }
        try {
            return InetAddress.getByName(direccion).getHostAddress();
        } catch (UnknownHostException exception) {
            return "desconocida";
        }
    }
}
