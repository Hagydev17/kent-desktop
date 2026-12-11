package com.hagydev.kentdesktop.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.util.Objects;

/* Usuario del sistema tal como lo devuelve GET /user */
public record User(
        Long id,
        String firstName,
        String lastName,
        String userName,
        UserRole role,
        @JsonProperty("isActive") Boolean isActive,
        LocalDateTime createdAt
) {

    public String fullName() {
        return (Objects.toString(firstName, "") + " " + Objects.toString(lastName, "")).trim();
    }

    public boolean active() {
        return Boolean.TRUE.equals(isActive);
    }
}
