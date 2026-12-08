package cl.louaraya.colecciones.dto;

import jakarta.validation.constraints.NotNull;

public record PublicacionContenidoRequest(@NotNull Boolean publicada) {}
