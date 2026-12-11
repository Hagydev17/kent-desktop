package com.hagydev.kentdesktop.model;

import java.util.Objects;

/* Cliente tal como lo devuelve GET /client */
public record Client(Long id, String firstName, String lastName, String phone, String address) {

    public String fullName() {
        return (Objects.toString(firstName, "") + " " + Objects.toString(lastName, "")).trim();
    }
}
