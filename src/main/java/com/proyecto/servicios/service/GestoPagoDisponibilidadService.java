package com.proyecto.servicios.service;

import com.proyecto.servicios.exception.GestoPagoClienteInvalidoException;
import com.proyecto.servicios.model.gestopago.GestoPagoClienteRegistroRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoDisponibilidadRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoDisponibilidadResponse;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoClienteRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoUsuarioRepository;
import jakarta.validation.Validator;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GestoPagoDisponibilidadService {
    private static final Set<String> CAMPOS = Set.of("correo", "curp", "rfc");
    private final GestoPagoClienteRepository clientes;
    private final GestoPagoUsuarioRepository usuarios;
    private final Validator validator;

    @Transactional(transactionManager = "sfTransactionManager", readOnly = true)
    public GestoPagoDisponibilidadResponse consultar(GestoPagoDisponibilidadRequest request) {
        if (request == null || request.campo() == null || !CAMPOS.contains(request.campo()) || request.valor() == null) {
            throw new GestoPagoClienteInvalidoException("El campo de registro no es válido");
        }
        String valor = request.valor().strip();
        valor = "correo".equals(request.campo()) ? valor.toLowerCase(Locale.ROOT) : valor.toUpperCase(Locale.ROOT);
        if (!validator.validateValue(GestoPagoClienteRegistroRequest.class, request.campo(), valor).isEmpty()) {
            throw new GestoPagoClienteInvalidoException("Revisa el formato del dato que deseas verificar");
        }
        boolean existe = switch (request.campo()) {
            case "correo" -> usuarios.existsByCorreoIgnoreCase(valor);
            case "curp" -> clientes.existsByCurpIgnoreCase(valor);
            case "rfc" -> clientes.existsByRfcIgnoreCase(valor);
            default -> throw new GestoPagoClienteInvalidoException("El campo de registro no es válido");
        };
        return new GestoPagoDisponibilidadResponse(!existe);
    }
}
