package com.hagydev.kentdesktop.ui;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.hagydev.kentdesktop.http.ApiClient;
import com.hagydev.kentdesktop.http.ApiClient.ApiException;
import com.hagydev.kentdesktop.http.ApiClient.ForbiddenException;
import com.hagydev.kentdesktop.http.ApiClient.UnauthorizedException;

import java.io.IOException;
import java.net.ConnectException;
import java.net.http.HttpTimeoutException;

/* Convierte excepciones en mensajes legibles para el usuario */
public final class Errors {

    private Errors() {}

    public static String describe(Throwable e) {
        if (e instanceof UnauthorizedException) return "Tu sesión expiró. Inicia sesión de nuevo.";
        if (e instanceof ForbiddenException)
            return "Acceso denegado: tu rol no tiene permiso para esta acción (o la sesión expiró).";
        if (e instanceof ApiException) return e.getMessage();
        if (e instanceof ConnectException || e instanceof HttpTimeoutException)
            return "No se pudo conectar con el servidor (" + ApiClient.BASE_URL + ").";
        if (e instanceof JsonProcessingException) return "El servidor devolvió una respuesta inesperada.";
        if (e instanceof IOException) return "Error de comunicación con el servidor.";
        if (e instanceof InterruptedException) return "La operación fue cancelada.";
        return "Error inesperado: " + e.getMessage();
    }

    /*
     * Manejo común: si la sesión expiró regresa al login.
     * Devuelve true si el error ya fue atendido y no hay que mostrarlo.
     */
    public static boolean handleSession(Throwable e) {
        if (e instanceof UnauthorizedException) {
            Navigator.sessionExpired();
            return true;
        }
        return false;
    }
}
