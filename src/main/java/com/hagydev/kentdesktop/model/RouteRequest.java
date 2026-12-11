package com.hagydev.kentdesktop.model;

/* Cuerpo para POST /route (solo name) y PATCH /route/{id}. Los null no se envían. */
public record RouteRequest(String name, Long collectorId) {}
