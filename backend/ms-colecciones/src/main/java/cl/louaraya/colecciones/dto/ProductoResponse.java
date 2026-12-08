package cl.louaraya.colecciones.dto;


import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

@Schema(description = "Producto persistido; su ID no cambia al ocultarlo o republicarlo")
public record ProductoResponse(Long id, String nombre, String descripcion, String categoria, String material,
    BigDecimal anchoCm, BigDecimal altoCm, BigDecimal precio, boolean disponible, boolean publicado) {
}
