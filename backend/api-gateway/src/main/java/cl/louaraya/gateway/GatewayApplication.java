package cl.louaraya.gateway;

import java.net.ConnectException;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@SpringBootApplication
public class GatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }

    @Bean
    GlobalFilter servicioNoDisponible() {
        // Una instancia puede cerrar antes de que Eureka actualice la caché del cliente.
        return (exchange, chain) -> chain.filter(exchange).onErrorMap(ConnectException.class,
                error -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Servicio temporalmente no disponible", error));
    }
}
