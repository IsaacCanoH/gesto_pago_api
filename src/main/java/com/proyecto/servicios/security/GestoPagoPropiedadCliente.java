package com.proyecto.servicios.security;

import org.springframework.security.access.AccessDeniedException;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoUsuarioRepository;

public final class GestoPagoPropiedadCliente {
    private GestoPagoPropiedadCliente() {
    }

    public static Integer obtenerId(GestoPagoUsuarioRepository usuarios, Integer usuarioId) {
        if (usuarioId == null) throw new AccessDeniedException("Acceso denegado");
        return usuarios.findById(usuarioId)
                .filter(usuario -> usuario.permiteAcceso() && usuario.getCliente() != null)
                .map(usuario -> usuario.getCliente().getId())
                .orElseThrow(() -> new AccessDeniedException("Acceso denegado"));
    }

    public static void comprobar(GestoPagoUsuarioRepository usuarios, Integer usuarioId, Integer clienteId) {
        if (!obtenerId(usuarios, usuarioId).equals(clienteId)) {
            throw new AccessDeniedException("Acceso denegado");
        }
    }
}
