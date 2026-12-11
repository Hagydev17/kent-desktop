package com.hagydev.kentdesktop.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

public class ApiClient {

    private static final String BASE_URL = "http://localhost:8081";

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    /* Autenticación — devuelve el token JWT */
    public String login(String username, String password) throws IOException, InterruptedException {
        String body = mapper.writeValueAsString(new LoginRequest(username, password));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 401) throw new UnauthorizedException("Credenciales incorrectas");
        if (response.statusCode() != 200) throw new ApiException("Error del servidor: " + response.statusCode());

        return mapper.readTree(response.body()).get("token").asText();
    }

    /* GET autenticado — deserializa la respuesta al tipo indicado */
    public <T> T get(String path, Class<T> type) throws IOException, InterruptedException {
        HttpRequest request = authenticatedRequest(path).GET().build();
        return send(request, type);
    }

    /* POST autenticado */
    public <T> T post(String path, Object requestBody, Class<T> type) throws IOException, InterruptedException {
        String body = mapper.writeValueAsString(requestBody);
        HttpRequest request = authenticatedRequest(path)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return send(request, type);
    }

    /* PATCH autenticado */
    public <T> T patch(String path, Object requestBody, Class<T> type) throws IOException, InterruptedException {
        String body = mapper.writeValueAsString(requestBody);
        HttpRequest request = authenticatedRequest(path)
                .header("Content-Type", "application/json")
                .method("PATCH", HttpRequest.BodyPublishers.ofString(body))
                .build();
        return send(request, type);
    }

    /* DELETE autenticado */
    public void delete(String path) throws IOException, InterruptedException {
        HttpRequest request = authenticatedRequest(path).DELETE().build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) throw new ApiException("Error: " + response.statusCode());
    }

    private HttpRequest.Builder authenticatedRequest(String path) {
        return HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + path))
                .header("Authorization", "Bearer " + SessionManager.getInstance().getToken());
    }

    private <T> T send(HttpRequest request, Class<T> type) throws IOException, InterruptedException {
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 401) throw new UnauthorizedException("Sesión expirada");
        if (response.statusCode() >= 400) throw new ApiException("Error: " + response.statusCode());
        return mapper.readValue(response.body(), type);
    }

    /* Record interno para serializar el login request */
    private record LoginRequest(String userName, String password) {}

    /* Excepciones */
    public static class UnauthorizedException extends RuntimeException {
        public UnauthorizedException(String msg) { super(msg); }
    }

    public static class ApiException extends RuntimeException {
        public ApiException(String msg) { super(msg); }
    }
}
