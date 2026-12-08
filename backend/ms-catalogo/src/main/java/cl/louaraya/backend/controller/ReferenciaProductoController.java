package cl.louaraya.backend.controller;

import cl.louaraya.backend.repository.ProductoRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.Set;

@RestController
public class ReferenciaProductoController {
    private final ProductoRepository productos;

    public ReferenciaProductoController(ProductoRepository productos) {
        this.productos = productos;
    }

    // Un ID archivado sigue existiendo a efectos de una asociación histórica.
    @PostMapping("/interno/productos/existen")
    @PreAuthorize("hasRole('ADMIN')")
    boolean existen(@RequestBody Set<Long> ids) {
        return productos.countByIdIn(ids) == ids.size();
    }
}
