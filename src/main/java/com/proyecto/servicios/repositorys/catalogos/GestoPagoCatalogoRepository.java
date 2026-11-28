package com.proyecto.servicios.repositorys.catalogos;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.model.catalogos.CatalogoEstado;
import com.proyecto.servicios.model.catalogos.CatalogoMunicipio;
import com.proyecto.servicios.model.catalogos.CatalogoNacionalidad;
import com.proyecto.servicios.model.catalogos.CatalogoOpcion;

import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Repository;

@Repository
public class GestoPagoCatalogoRepository {
    private final List<CatalogoOpcion> paises;
    private final List<CatalogoNacionalidad> nacionalidades;
    private final List<CatalogoOpcion> ocupaciones;
    private final Set<String> idsPaises;
    private final Set<String> idsEstados;
    private final Map<String, List<CatalogoEstado>> estadosPorPais;
    private final Map<String, List<CatalogoMunicipio>> municipiosPorEstado;

    public GestoPagoCatalogoRepository(ObjectMapper mapper, ResourceLoader resources) {
        paises = leer(mapper, resources, "paises.json", CatalogoOpcion.class);
        var estados = leer(mapper, resources, "estados.json", CatalogoEstado.class);
        var municipios = leer(mapper, resources, "municipios.json", CatalogoMunicipio.class);
        nacionalidades = leer(mapper, resources, "nacionalidades.json", CatalogoNacionalidad.class);
        ocupaciones = leer(mapper, resources, "ocupaciones.json", CatalogoOpcion.class);
        idsPaises = paises.stream().map(CatalogoOpcion::id).collect(Collectors.toUnmodifiableSet());
        idsEstados = estados.stream().map(CatalogoEstado::id).collect(Collectors.toUnmodifiableSet());
        estadosPorPais = agrupar(estados, CatalogoEstado::idPais);
        municipiosPorEstado = agrupar(municipios, CatalogoMunicipio::idEstado);
    }

    public List<CatalogoOpcion> consultarPaises() {
        return paises;
    }

    public List<CatalogoEstado> consultarEstados(String idPais) {
        return estadosPorPais.getOrDefault(idPais, List.of());
    }

    public List<CatalogoMunicipio> consultarMunicipios(String idEstado) {
        return municipiosPorEstado.getOrDefault(idEstado, List.of());
    }

    public List<CatalogoNacionalidad> consultarNacionalidades() {
        return nacionalidades;
    }

    public List<CatalogoOpcion> consultarOcupaciones() {
        return ocupaciones;
    }

    public boolean existePais(String idPais) {
        return idsPaises.contains(idPais);
    }

    public boolean existeEstado(String idEstado) {
        return idsEstados.contains(idEstado);
    }

    private static <T> List<T> leer(ObjectMapper mapper, ResourceLoader resources,
            String archivo, Class<T> tipo) {
        var resource = resources.getResource("classpath:catalogos/" + archivo);
        try (var stream = resource.getInputStream()) {
            List<T> datos = mapper.readValue(stream,
                    mapper.getTypeFactory().constructCollectionType(List.class, tipo));
            if (datos == null || datos.isEmpty()) {
                throw new IllegalStateException("El catálogo está vacío: " + archivo);
            }
            return List.copyOf(datos);
        } catch (IOException exception) {
            throw new IllegalStateException("No fue posible cargar el catálogo: " + archivo, exception);
        }
    }

    private static <T> Map<String, List<T>> agrupar(List<T> datos, Function<T, String> clave) {
        return Map.copyOf(datos.stream().collect(Collectors.groupingBy(clave,
                Collectors.collectingAndThen(Collectors.toList(), List::copyOf))));
    }
}
