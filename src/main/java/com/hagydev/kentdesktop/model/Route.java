package com.hagydev.kentdesktop.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

/* Ruta de cobranza tal como la devuelve GET /route */
public record Route(
        Long id,
        String name,
        Long collectorId,
        @JsonProperty("isActive") Boolean isActive,
        LocalDateTime createdAt
) {

    public boolean active() {
        return Boolean.TRUE.equals(isActive);
    }
}
