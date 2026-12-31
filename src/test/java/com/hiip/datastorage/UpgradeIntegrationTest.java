package com.hiip.datastorage;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.hiip.datastorage.entity.User;
import com.hiip.datastorage.repository.UserRepository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "hiip.admin.username=upgrade-test-admin",
        "hiip.admin.password=upgrade-test-password",
        "hiip.admin.email=upgrade-test@example.invalid",
        "spring.h2.console.enabled=true",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class UpgradeIntegrationTest {
    @LocalServerPort
    private int port;

    @Autowired
    private JsonMapper mapper;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder passwords;

    private final HttpClient client = HttpClient.newHttpClient();

    private HttpResponse<String> request(String method, String path, String body, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        return client.send(request.method(method, body == null
                ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void applicationPreservesSecurityJsonPersistenceAndApiDocumentation() throws Exception {
        assertThat(request("GET", "/actuator/health", null, null).statusCode()).isEqualTo(200);
        assertThat(request("GET", "/api/v1/data", null, null).statusCode()).isEqualTo(401);
        assertThat(request("GET", "/api/v1/data/1", null, null).statusCode()).isEqualTo(401);
        assertThat(request("GET", "/api/v1/users", null, null).statusCode()).isEqualTo(401);
        HttpResponse<String> docs = request("GET", "/v3/api-docs", null, null);
        assertThat(docs.statusCode()).isEqualTo(200);
        assertThat(mapper.readTree(docs.body()).path("paths").has("/api/v1/data")).isTrue();
        assertThat(request("GET", "/swagger-ui.html", null, null).statusCode()).isBetween(200, 399);
        assertThat(request("GET", "/h2-console/", null, null).statusCode()).isEqualTo(200);

        HttpResponse<String> login = request("POST", "/api/v1/auth/login",
                "{\"username\":\"upgrade-test-admin\",\"password\":\"upgrade-test-password\"}", null);
        assertThat(login.statusCode()).isEqualTo(200);
        String token = mapper.readTree(login.body()).path("accessToken").asText();
        assertThat(token).isNotBlank();
        assertThat(request("GET", "/api/v1/users", null, token).statusCode()).isEqualTo(200);

        users.save(new User("upgrade-test-user", passwords.encode("upgrade-test-password"),
            "upgrade-test-user@example.invalid"));
        HttpResponse<String> userLogin = request("POST", "/api/v1/auth/login",
            "{\"username\":\"upgrade-test-user\",\"password\":\"upgrade-test-password\"}", null);
        assertThat(userLogin.statusCode()).isEqualTo(200);
        String userToken = mapper.readTree(userLogin.body()).path("accessToken").asText();
        assertThat(request("GET", "/api/v1/users", null, userToken).statusCode()).isEqualTo(403);
        assertThat(request("GET", "/api/v1/data", null, userToken).statusCode()).isEqualTo(200);

        HttpResponse<String> create = request("POST", "/api/v1/data",
                "{\"content\":{\"name\":\"example\",\"nested\":{\"count\":3},\"active\":true},\"tags\":[\"upgrade\"]}", token);
        assertThat(create.statusCode()).isEqualTo(201);
        JsonNode created = mapper.readTree(create.body());
        assertThat(created.path("content").path("nested").path("count").asInt()).isEqualTo(3);
        HttpResponse<String> loaded = request("GET", "/api/v1/data/" + created.path("id").asText(), null, token);
        assertThat(loaded.statusCode()).isEqualTo(200);
        assertThat(mapper.readTree(loaded.body()).path("content")).isEqualTo(created.path("content"));
    }
}
