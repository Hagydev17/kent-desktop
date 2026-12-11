package com.hagydev.kentdesktop.http;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/*
 * Cliente HTTP de la API REST de Kent.
 * Todos los métodos son bloqueantes: llamarlos siempre desde un hilo de fondo (ver ui.Async).
 */
public class ApiClient {

    /* Se puede sobrescribir al arrancar con -Dkent.api.url=http://otro-host:8081 */
    public static final String BASE_URL = System.getProperty("kent.api.url", "http://localhost:8081");

    private static final ApiClient INSTANCE = new ApiClient();

    /* Traducción de los mensajes que el backend devuelve en inglés */
    private static final Map<String, String> MESSAGES = Map.of(
            "Client already has an active credit", "El cliente ya tiene un crédito activo",
            "Credit is not active", "El crédito no está activo; ya no acepta pagos",
            "Credit is already closed", "El crédito ya está cerrado",
            "Cannot update a non-active credit", "Solo se pueden editar créditos activos",
            "Collector not found", "No existe el cobrador indicado",
            "Credit not found", "No existe el crédito indicado",
            "Payment not found", "No existe el pago indicado"
    );

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .build();

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .setSerializationInclusion(JsonInclude.Include.NON_NULL);

    public static ApiClient getInstance() {
        return INSTANCE;
    }

    /* Autenticación — devuelve el token JWT */
    public String login(String username, String password) throws IOException, InterruptedException {
        String body = mapper.writeValueAsString(new LoginRequest(username, password));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/auth/login"))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 401) throw new UnauthorizedException("Credenciales incorrectas");
        if (response.statusCode() != 200) throw new ApiException(response.statusCode(), errorMessage(response));

        return mapper.readTree(response.body()).get("token").asText();
    }

    /* GET autenticado — deserializa la respuesta al tipo indicado */
    public <T> T get(String path, Class<T> type) throws IOException, InterruptedException {
        return read(execute(authenticated(path).GET().build()), mapper.constructType(type));
    }

    /* GET autenticado de una colección: GET /client → List<Client> */
    public <T> List<T> getList(String path, Class<T> elementType) throws IOException, InterruptedException {
        JavaType listType = mapper.getTypeFactory().constructCollectionType(List.class, elementType);
        List<T> result = read(execute(authenticated(path).GET().build()), listType);
        return result == null ? List.of() : result;
    }

    /* POST autenticado */
    public <T> T post(String path, Object requestBody, Class<T> type) throws IOException, InterruptedException {
        HttpRequest request = authenticated(path)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(requestBody)))
                .build();
        return read(execute(request), mapper.constructType(type));
    }

    /* PATCH autenticado */
    public <T> T patch(String path, Object requestBody, Class<T> type) throws IOException, InterruptedException {
        HttpRequest request = authenticated(path)
                .header("Content-Type", "application/json")
                .method("PATCH", HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(requestBody)))
                .build();
        return read(execute(request), mapper.constructType(type));
    }

    /* PATCH autenticado sin cuerpo (por ejemplo PATCH /credit/{id}/close) */
    public <T> T patch(String path, Class<T> type) throws IOException, InterruptedException {
        HttpRequest request = authenticated(path)
                .method("PATCH", HttpRequest.BodyPublishers.noBody())
                .build();
        return read(execute(request), mapper.constructType(type));
    }

    /* DELETE autenticado */
    public void delete(String path) throws IOException, InterruptedException {
        try {
            execute(authenticated(path).DELETE().build());
        } catch (ApiException e) {
            /* Un 500 al eliminar casi siempre es una llave foránea: el registro tiene datos asociados */
            if (e.getStatus() >= 500) {
                throw new ApiException(e.getStatus(),
                        "No se puede eliminar: el registro tiene información asociada (créditos, pagos o rutas).");
            }
            throw e;
        }
    }

    private HttpRequest.Builder authenticated(String path) {
        return HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + path))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + SessionManager.getInstance().getToken());
    }

    /* Envía la petición y valida el código de estado; devuelve el cuerpo crudo */
    private String execute(HttpRequest request) throws IOException, InterruptedException {
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        int status = response.statusCode();
        if (status == 401) throw new UnauthorizedException("Sesión expirada");
        if (status == 403) throw new ForbiddenException("Acceso denegado");
        if (status >= 400) throw new ApiException(status, errorMessage(response));
        return response.body() == null ? "" : response.body();
    }

    private <T> T read(String body, JavaType type) throws IOException {
        if (body.isBlank()) return null;
        return mapper.readValue(body, type);
    }

    /*
     * El backend responde errores en tres formatos:
     *  - texto plano ("Client not found")
     *  - mapa de validación ({"amount": "Amount is required"})
     *  - error por defecto de Spring ({"status":500,"error":"...","path":"..."})
     */
    private String errorMessage(HttpResponse<String> response) {
        String body = response.body();
        int status = response.statusCode();
        if (body == null || body.isBlank()) return defaultMessage(status);
        try {
            JsonNode node = mapper.readTree(body);
            if (node.isTextual()) return translate(node.asText());
            if (node.isObject()) {
                if (node.has("status") && node.has("error")) {
                    JsonNode message = node.get("message");
                    return message != null && !message.asText().isBlank()
                            ? translate(message.asText())
                            : defaultMessage(status);
                }
                List<String> messages = new ArrayList<>();
                Iterator<JsonNode> values = node.elements();
                while (values.hasNext()) messages.add(translate(values.next().asText()));
                if (!messages.isEmpty()) return String.join("\n", messages);
            }
        } catch (IOException ignored) {
            /* No era JSON: se usa el texto tal cual */
        }
        return body.length() <= 200 ? translate(body.trim()) : defaultMessage(status);
    }

    private static String translate(String message) {
        String known = MESSAGES.get(message);
        if (known != null) return known;
        if (message.toLowerCase().contains("not found")) return "El registro no existe o fue eliminado";
        return message;
    }

    private static String defaultMessage(int status) {
        if (status == 404) return "Recurso no encontrado (404)";
        if (status == 409) return "Conflicto con el estado actual del registro (409)";
        if (status >= 500) return "Error interno del servidor (" + status + ")";
        return "La petición fue rechazada por el servidor (" + status + ")";
    }

    /* Record interno para serializar el login request */
    private record LoginRequest(String userName, String password) {}

    /* Excepciones */
    public static class UnauthorizedException extends RuntimeException {
        public UnauthorizedException(String msg) { super(msg); }
    }

    /*
     * 403: el rol no tiene permiso. Ojo: el backend también responde 403
     * cuando el token es inválido o expiró, no se pueden distinguir.
     */
    public static class ForbiddenException extends RuntimeException {
        public ForbiddenException(String msg) { super(msg); }
    }

    public static class ApiException extends RuntimeException {
        private final int status;

        public ApiException(String msg) { this(0, msg); }

        public ApiException(int status, String msg) {
            super(msg);
            this.status = status;
        }

        public int getStatus() { return status; }
    }
}
