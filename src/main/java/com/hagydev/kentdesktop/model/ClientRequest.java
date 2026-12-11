package com.hagydev.kentdesktop.model;

/* Cuerpo para POST /client y PATCH /client/{id} */
public record ClientRequest(String firstName, String lastName, String phone, String address) {}
