package com.proyecto.servicios.service.Impl;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Pattern;

import com.proyecto.servicios.exception.GestoPagoCatalogoNoEncontradoException;
import com.proyecto.servicios.model.catalogos.CatalogoEstado;
import com.proyecto.servicios.model.catalogos.CatalogoMunicipio;
import com.proyecto.servicios.model.catalogos.CatalogoNacionalidad;
import com.proyecto.servicios.model.catalogos.CatalogoOpcion;
import com.proyecto.servicios.repositorys.catalogos.GestoPagoCatalogoRepository;
import com.proyecto.servicios.service.GestoPagoCatalogoService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class GestoPagoCatalogoServiceImpl implements GestoPagoCatalogoService {
    private static final Pattern ACENTOS = Pattern.compile("\\p{M}+");
    private final GestoPagoCatalogoRepository catalogoRepository;

    @Override
    public List<CatalogoOpcion> consultarPaises(String busqueda) {
        return filtrar(catalogoRepository.consultarPaises(), busqueda, CatalogoOpcion::nombre);
    }

    @Override
    public List<CatalogoEstado> consultarEstados(String idPais, String busqueda) {
        String id = normalizarId(idPais);
        if (!catalogoRepository.existePais(id)) {
            throw new GestoPagoCatalogoNoEncontradoException("País no encontrado en el catálogo");
        }
        return filtrar(catalogoRepository.consultarEstados(id), busqueda, CatalogoEstado::nombre);
    }

    @Override
    public List<CatalogoMunicipio> consultarMunicipios(String idEstado, String busqueda) {
        String id = normalizarId(idEstado);
        if (!catalogoRepository.existeEstado(id)) {
            throw new GestoPagoCatalogoNoEncontradoException("Estado no encontrado en el catálogo");
        }
        return filtrar(catalogoRepository.consultarMunicipios(id), busqueda, CatalogoMunicipio::nombre);
    }

    @Override
    public List<CatalogoNacionalidad> consultarNacionalidades(String busqueda) {
        return filtrar(catalogoRepository.consultarNacionalidades(), busqueda, CatalogoNacionalidad::nombre);
    }

    @Override
    public List<CatalogoOpcion> consultarOcupaciones(String busqueda) {
        return filtrar(catalogoRepository.consultarOcupaciones(), busqueda,
                opcion -> opcion.nombre() + (opcion.descripcion() == null ? "" : " " + opcion.descripcion()));
    }

    private static <T> List<T> filtrar(List<T> opciones, String busqueda, Function<T, String> nombre) {
        String texto = normalizarTexto(busqueda);
        return opciones.stream()
                .filter(opcion -> normalizarTexto(nombre.apply(opcion)).contains(texto))
                .sorted(Comparator.comparing(opcion -> normalizarTexto(nombre.apply(opcion))))
                .toList();
    }

    private static String normalizarTexto(String texto) {
        return texto == null ? "" : ACENTOS.matcher(Normalizer.normalize(texto, Normalizer.Form.NFD))
                .replaceAll("").strip().toLowerCase(Locale.ROOT);
    }

    private static String normalizarId(String id) {
        return id == null ? "" : id.strip().toUpperCase(Locale.ROOT);
    }
}
