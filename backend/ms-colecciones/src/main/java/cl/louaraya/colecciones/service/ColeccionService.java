package cl.louaraya.colecciones.service;

import cl.louaraya.colecciones.dto.*;
import cl.louaraya.colecciones.exception.ContenidoInvalido;
import cl.louaraya.colecciones.exception.ContenidoNoEncontrado;
import cl.louaraya.colecciones.model.entity.Coleccion;

import cl.louaraya.colecciones.repository.ColeccionRepository;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class ColeccionService {
    private final ColeccionRepository colecciones;
    private final CatalogoClient productos;

    public ColeccionService(ColeccionRepository colecciones, CatalogoClient productos) {
        this.colecciones = colecciones;
        this.productos = productos;
    }

    public List<ColeccionResponse.Publica> publicas() {
        var lista = colecciones.findByActivaTrueAndPublicadaTrueOrderByIdDesc();
        var publicados = lista.stream().allMatch(c -> c.getProductos().isEmpty())
                ? Map.<Long, ProductoResponse>of() : productos.publicados();
        return lista.stream().map(c -> publica(c, publicados)).toList();
    }

    public ColeccionResponse.Publica publica(Long id) {
        var c = colecciones.findByIdAndActivaTrueAndPublicadaTrue(id).orElseThrow(this::noEncontrada);
        return publica(c, c.getProductos().isEmpty() ? Map.of() : productos.publicados());
    }

    @PreAuthorize("hasRole('ADMIN')")
    public List<ColeccionResponse> todas() {
        return colecciones.findAllByOrderByIdDesc().stream().map(this::respuesta).toList();
    }

    @PreAuthorize("hasRole('ADMIN')")
    public ColeccionResponse detalle(Long id) {
        return respuesta(colecciones.findById(id).orElseThrow(this::noEncontrada));
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public ColeccionResponse crear(ColeccionRequest datos) {
        return respuesta(colecciones.save(new Coleccion(datos, miembros(datos))));
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public ColeccionResponse editar(Long id, ColeccionRequest datos) {
        Coleccion coleccion = buscarParaModificar(id);
        coleccion.actualizar(datos, miembros(datos));
        return respuesta(coleccion);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public ColeccionResponse publicar(Long id, boolean publicada) {
        Coleccion coleccion = buscarParaModificar(id);
        validarPublicacion(publicada, coleccion.getProductos());
        coleccion.publicar(publicada);
        return respuesta(coleccion);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void desactivar(Long id) {
        buscarParaModificar(id).desactivar();
    }

    private Set<Long> miembros(ColeccionRequest datos) {
        validarPublicacion(datos.publicada(), datos.productos());
        if (!datos.productos().isEmpty() && !productos.existen(datos.productos())) {
            throw new ContenidoInvalido(Map.of("productos", "Uno o más productos no existen"));
        }
        return datos.productos();
    }

    private void validarPublicacion(boolean publicada, Set<?> miembros) {
        if (publicada && miembros.isEmpty()) {
            throw new ContenidoInvalido(Map.of("productos", "Asocia al menos un producto para publicar"));
        }
    }

    private Coleccion buscarParaModificar(Long id) {
        return colecciones.findColeccionById(id).orElseThrow(this::noEncontrada);
    }

    private ContenidoNoEncontrado noEncontrada() {
        return new ContenidoNoEncontrado("Colección no encontrada");
    }

    private ColeccionResponse respuesta(Coleccion c) {
        List<Long> ids = c.getProductos().stream().sorted().toList();
        return new ColeccionResponse(c.getId(), c.getNombre(), c.getDescripcion(), c.isActiva(), c.isPublicada(), ids);
    }

    private ColeccionResponse.Publica publica(Coleccion c, Map<Long, ProductoResponse> publicados) {
        List<ProductoResponse> visibles = c.getProductos().stream()
            .sorted().filter(publicados::containsKey).map(publicados::get).toList();
        return new ColeccionResponse.Publica(c.getId(), c.getNombre(), c.getDescripcion(), c.isActiva(), c.isPublicada(), visibles);
    }
}
