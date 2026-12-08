package cl.louaraya.colecciones;

import cl.louaraya.colecciones.repository.ColeccionRepository;
import cl.louaraya.colecciones.service.CatalogoClient;
import cl.louaraya.colecciones.service.ColeccionService;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class ColeccionServiceTest {
    @Test void listadoVacioNoDependeDeLaDisponibilidadDeCatalogo() {
        var colecciones = mock(ColeccionRepository.class);
        var catalogo = mock(CatalogoClient.class);
        when(colecciones.findByActivaTrueAndPublicadaTrueOrderByIdDesc()).thenReturn(List.of());
        assertTrue(new ColeccionService(colecciones, catalogo).publicas().isEmpty());
        verifyNoInteractions(catalogo);
    }
}
