package com.hagydev.kentdesktop.http;

public class SessionManager {

    private static SessionManager instance;
    private String token;

    private SessionManager() {}

    public static SessionManager getInstance() {
        if (instance == null) instance = new SessionManager();
        return instance;
    }

    public String getToken() { return token; }

    public void setToken(String token) { this.token = token; }

    public boolean isAuthenticated() { return token != null && !token.isBlank(); }

    public void clear() { token = null; }
}
