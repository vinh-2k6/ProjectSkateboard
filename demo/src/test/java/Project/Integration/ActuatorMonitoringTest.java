package Project.Integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.TestPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "management.endpoints.web.exposure.include=health,info,metrics,prometheus",
        "management.metrics.distribution.percentiles-histogram.http.server.requests=true",
        "management.health.redis.enabled=false",
        "management.health.mail.enabled=false"
})
class ActuatorMonitoringTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtEncoder jwtEncoder;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private String generateToken(String role) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .subject("monitor@gmail.com")
                .claim("id", 1)
                .claim("scope", "ROLE_" + role)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private HttpResponse<String> sendGet(String path, String bearerToken) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + path))
                .GET();
        if (bearerToken != null) {
            builder.header("Authorization", "Bearer " + bearerToken);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void healthEndpoint_shouldBePublicAndReturnUp() throws Exception {
        HttpResponse<String> response = sendGet("/actuator/health", null);

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"status\":\"UP\""));
    }

    @Test
    void prometheusEndpoint_shouldBePublicAndExposeHttpAndJvmMetrics() throws Exception {
        // Trigger an HTTP request so http_server_requests_seconds_bucket is populated
        HttpResponse<String> apiResponse = sendGet("/api/v1/brands", null);
        assertEquals(200, apiResponse.statusCode());

        HttpResponse<String> metricsResponse = sendGet("/actuator/prometheus", null);

        assertEquals(200, metricsResponse.statusCode());
        assertTrue(metricsResponse.body().contains("jvm_memory_used_bytes"));
        assertTrue(metricsResponse.body().contains("http_server_requests_seconds_bucket"));
    }

    @Test
    void metricsEndpoint_shouldRequireAdminRole() throws Exception {
        assertEquals(401, sendGet("/actuator/metrics", null).statusCode());
        assertEquals(403, sendGet("/actuator/metrics", generateToken("USER")).statusCode());
        assertEquals(200, sendGet("/actuator/metrics", generateToken("ADMIN")).statusCode());
    }
}
