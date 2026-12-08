package cl.louaraya.colecciones;

import cl.louaraya.colecciones.dto.ColeccionRequest;
import cl.louaraya.colecciones.service.ColeccionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ColeccionApiTest {
    private static final String COLECCIONES = "/api/colecciones";
    private static final String ADMIN_COLECCIONES = "/api/admin/colecciones";

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    cl.louaraya.colecciones.service.CatalogoClient catalogo;

    private cl.louaraya.colecciones.dto.ProductoResponse producto(long id, boolean disponible) {
        return new cl.louaraya.colecciones.dto.ProductoResponse(id, "Producto", "Detalle", "Interiores", "Algodón",
            java.math.BigDecimal.ONE, java.math.BigDecimal.ONE, java.math.BigDecimal.TEN, disponible, true);
    }

    @org.junit.jupiter.api.BeforeEach void productosDePrueba() {
        org.mockito.Mockito.when(catalogo.existen(org.mockito.ArgumentMatchers.anySet())).thenAnswer(inv ->
            Set.of(1L, 2L, 3L, 6L).containsAll(inv.<Set<Long>>getArgument(0)));
        org.mockito.Mockito.when(catalogo.publicados()).thenReturn(java.util.Map.of(2L, producto(2,true), 6L, producto(6,false)));
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired ColeccionService colecciones;

    @Test void administraColeccionYReemplazaAsociacionesSinBorrarProductos() throws Exception {
        long id = crearColeccion(new ColeccionRequest(" Tapices ", "Tejidos de algodón natural", true, false, Set.of(1L, 2L)));
        String admin = ADMIN_COLECCIONES + "/" + id;
        String publica = COLECCIONES + "/" + id;
        mvc.perform(get(admin).with(admin())).andExpect(status().isOk())
            .andExpect(jsonPath("$.nombre").value("Tapices")).andExpect(jsonPath("$.productos").value(contains(1, 2)));
        mvc.perform(get(ADMIN_COLECCIONES).with(admin())).andExpect(jsonPath("$[*].id").value(hasItem((int) id)));
        mvc.perform(get(publica)).andExpect(status().isNotFound());

        var actualizada = new ColeccionRequest("Tapices de pared", "Selección de tejidos de algodón", true, true, Set.of(2L, 6L));
        mvc.perform(put(admin).with(admin()).contentType(MediaType.APPLICATION_JSON).content(json(actualizada)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.productos").value(contains(2, 6)));
        mvc.perform(get(publica)).andExpect(status().isOk())
            .andExpect(jsonPath("$.productos[*].id").value(contains(2, 6)))
            .andExpect(jsonPath("$.productos[1].disponible").value(false));
        mvc.perform(get(COLECCIONES)).andExpect(jsonPath("$[*].id").value(hasItem((int) id)));

        mvc.perform(delete(admin).with(admin())).andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get(publica)).andExpect(status().isNotFound());
        mvc.perform(get(COLECCIONES)).andExpect(jsonPath("$[*].id").value(not(hasItem((int) id))));
        mvc.perform(get(admin).with(admin())).andExpect(status().isOk())
            .andExpect(jsonPath("$.activa").value(false)).andExpect(jsonPath("$.productos").value(contains(2, 6)));



        mvc.perform(put(admin).with(admin()).contentType(MediaType.APPLICATION_JSON).content(json(actualizada)))
            .andExpect(status().isOk());
        mvc.perform(patch(admin + "/publicacion").with(admin()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"publicada\":false}")).andExpect(status().isOk());
        mvc.perform(get(publica)).andExpect(status().isNotFound());
    }

    @Test void conservaVinculosConProductosArchivadosYOcultosSinExponerlos() throws Exception {
        long id = crearColeccion(new ColeccionRequest("Tapices", "Selección para la casa", true, true, Set.of(1L, 2L, 3L)));
        org.mockito.Mockito.when(catalogo.publicados()).thenReturn(java.util.Map.of(3L, producto(3,true)));
        mvc.perform(get(COLECCIONES + "/" + id)).andExpect(status().isOk())
            .andExpect(jsonPath("$.productos[*].id").value(contains(3)));
        mvc.perform(get(ADMIN_COLECCIONES + "/" + id).with(admin()))
            .andExpect(jsonPath("$.productos").value(contains(1, 2, 3)));
    }

    @Test void validaDatosAsociacionesEIdentificadoresDeColeccion() throws Exception {
        mvc.perform(post(ADMIN_COLECCIONES).with(admin()).contentType(MediaType.APPLICATION_JSON)
            .content(json(new ColeccionRequest(" A ", " Corto ", true, false, Set.of(0L)))))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores.nombre").exists())
            .andExpect(jsonPath("$.errores.descripcion").exists());
        mvc.perform(post(ADMIN_COLECCIONES).with(admin()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"nombre\":\"Tapices\",\"descripcion\":\"Selección para la casa\",\"activa\":true,\"publicada\":false,\"productos\":[0]}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post(ADMIN_COLECCIONES).with(admin()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"nombre\":\"Tapices\",\"descripcion\":\"Selección para la casa\",\"activa\":true,\"publicada\":false,\"productos\":[1.9]}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post(ADMIN_COLECCIONES).with(admin()).contentType(MediaType.APPLICATION_JSON)
            .content(json(new ColeccionRequest("Tapices", "Selección para la casa", true, true, Set.of(999999L)))))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores.productos").exists());
        long id = crearColeccion(new ColeccionRequest("Tapices", "Selección para la casa", true, false, Set.of()));
        mvc.perform(patch(ADMIN_COLECCIONES + "/" + id + "/publicacion").with(admin())
            .contentType(MediaType.APPLICATION_JSON).content("{\"publicada\":true}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores.productos").exists());

        mvc.perform(put(ADMIN_COLECCIONES + "/" + id).with(admin()).contentType(MediaType.APPLICATION_JSON)
            .content(json(new ColeccionRequest("Tapices", "Selección para la casa", true, false, Set.of(1L, 999999L)))))
            .andExpect(status().isBadRequest());
        mvc.perform(get(ADMIN_COLECCIONES + "/" + id).with(admin()))
            .andExpect(jsonPath("$.productos.length()").value(0));
        assertEquals(0, jdbc.queryForObject("select count(*) from coleccion_productos where coleccion_id = ?", Integer.class, id));
        mvc.perform(get(COLECCIONES + "/no-numero")).andExpect(status().isBadRequest());
        mvc.perform(get(ADMIN_COLECCIONES + "/0").with(admin())).andExpect(status().isBadRequest());
        mvc.perform(delete(ADMIN_COLECCIONES + "/999999").with(admin())).andExpect(status().isNotFound());
    }

    @Test void exigeAutenticacionEnTodasLasOperacionesAdministrativas() throws Exception {
        for (String ruta : new String[]{ADMIN_COLECCIONES}) {
            mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
            mvc.perform(get(ruta + "/1")).andExpect(status().isUnauthorized());
            mvc.perform(post(ruta)).andExpect(status().isUnauthorized());
            mvc.perform(put(ruta + "/1")).andExpect(status().isUnauthorized());
            mvc.perform(patch(ruta + "/1/publicacion")).andExpect(status().isUnauthorized());
            mvc.perform(delete(ruta + "/1")).andExpect(status().isUnauthorized());
        }
    }

    @Test void contenidoIncompletoDevuelveErroresDeSusCampos() throws Exception {
        for (String endpoint : new String[]{ADMIN_COLECCIONES}) {
            mvc.perform(post(endpoint).with(admin()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.descripcion").exists())
                .andExpect(jsonPath("$.errores.nombre").exists());
        }
    }

    @Test @WithMockUser(roles = "CLIENTE")
    void rechazaRolClienteEnHttpYServicio() throws Exception {
        assertThrows(AccessDeniedException.class, () -> colecciones.desactivar(1L));
        mvc.perform(delete(ADMIN_COLECCIONES + "/1")).andExpect(status().isForbidden());
    }

    @Test void openApiExponeOperacionesNuevasYAutenticacion() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/api/colecciones/{id}'].get").exists())
            .andExpect(jsonPath("$.paths['/api/admin/colecciones'].post.responses['201']").exists());
    }

    private long crearColeccion(ColeccionRequest datos) throws Exception {
        return crear(ADMIN_COLECCIONES, datos);
    }

    private long crear(String ruta, Object datos) throws Exception {
        var respuesta = mvc.perform(post(ruta).with(admin()).contentType(MediaType.APPLICATION_JSON).content(json(datos)))
            .andExpect(status().isCreated()).andReturn().getResponse();
        long id = mapper.readTree(respuesta.getContentAsString()).get("id").asLong();
        assertEquals(ruta + "/" + id, respuesta.getHeader("Location"));
        return id;
    }

    private String json(Object datos) throws Exception { return mapper.writeValueAsString(datos); }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor admin() {
        return httpBasic("admin-test", "SoloPruebas123!");
    }
}
