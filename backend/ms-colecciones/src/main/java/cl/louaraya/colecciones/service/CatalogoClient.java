package cl.louaraya.colecciones.service;

import cl.louaraya.colecciones.dto.ProductoResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class CatalogoClient {
    private final LoadBalancerClient discovery;
    private final RestClient http;
    private final String usuario;
    private final String clave;

    public CatalogoClient(LoadBalancerClient discovery, @Value("${lou.security.usuario}") String usuario,
                          @Value("${lou.security.clave}") String clave) {
        this.discovery = discovery;
        this.usuario = usuario;
        this.clave = clave;
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        http = RestClient.builder().requestFactory(factory).build();
    }

    private URI destino(String ruta) {
        ServiceInstance instancia = discovery.choose("MS-CATALOGO");
        if (instancia == null || !Set.of("127.0.0.1", "localhost").contains(instancia.getHost())) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Catálogo local no disponible");
        }
        return instancia.getUri().resolve(ruta);
    }

    public boolean existen(Set<Long> ids) {
        try {
            Boolean existen = http.post().uri(destino("/interno/productos/existen"))
                    .headers(h -> h.setBasicAuth(usuario, clave, StandardCharsets.UTF_8))
                    .body(ids).retrieve().body(Boolean.class);
            if (existen == null) throw new RestClientException("Respuesta vacía");
            return existen;
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No se pudo validar en Catálogo", ex);
        }
    }

    public Map<Long, ProductoResponse> publicados() {
        try {
            ProductoResponse[] lista = http.get().uri(destino("/api/productos")).retrieve().body(ProductoResponse[].class);
            if (lista == null) throw new RestClientException("Respuesta vacía");
            return Arrays.stream(lista).collect(Collectors.toMap(ProductoResponse::id, Function.identity()));
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No se pudo consultar Catálogo", ex);
        }
    }
}
