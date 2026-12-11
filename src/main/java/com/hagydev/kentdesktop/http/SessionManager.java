package com.hagydev.kentdesktop.http;

/*
 * Sesión del usuario autenticado. El JWT del backend solo incluye el username
 * (sin rol ni id), por eso se guarda el nombre con el que se inició sesión.
 */
public class SessionManager {

    private static final SessionManager INSTANCE = new SessionManager();

    /* volatile: se lee desde los hilos de fondo que hacen las peticiones */
    private volatile String token;
    private volatile String userName;

    private SessionManager() {}

    public static SessionManager getInstance() { return INSTANCE; }

    public void start(String token, String userName) {
        this.token = token;
        this.userName = userName;
    }

    public String getToken() { return token; }

    public void setToken(String token) { this.token = token; }

    public String getUserName() { return userName; }

    public boolean isAuthenticated() { return token != null && !token.isBlank(); }

    public void clear() {
        token = null;
        userName = null;
    }
}
