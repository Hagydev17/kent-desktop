package com.hagydev.kentdesktop.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/*
 * Cuerpo para POST /user y PATCH /user/{id}.
 * Los campos null no se serializan, así el PATCH solo cambia lo que se envía
 * (por ejemplo, password vacío = conservar la contraseña actual).
 */
public record UserRequest(
        String firstName,
        String lastName,
        String userName,
        String password,
        UserRole role,
        @JsonProperty("isActive") Boolean isActive
) {}
