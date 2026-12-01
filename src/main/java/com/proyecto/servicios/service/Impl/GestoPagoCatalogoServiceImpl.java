package com.proyecto.servicios.service.Impl;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Pattern;

import com.proyecto.servicios.model.catalogos.CatalogoNacionalidad;
import com.proyecto.servicios.model.catalogos.CatalogoOpcion;
import com.proyecto.servicios.model.catalogos.CatalogoPais;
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
    public List<CatalogoPais> consultarPaises(String busqueda) {
        return filtrar(catalogoRepository.consultarPaises(), busqueda, CatalogoPais::nombre);
    }

    @Override
    public List<CatalogoNacionalidad> consultarNacionalidades(String busqueda) {
        return filtrar(catalogoRepository.consultarNacionalidades(), busqueda, CatalogoNacionalidad::nombre);
    }

    @Override
    public List<CatalogoOpcion> consultarOcupaciones(String busqueda) {
        return filtrar(catalogoRepository.consultarOcupaciones(), busqueda,
                CatalogoOpcion::nombre);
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

}
