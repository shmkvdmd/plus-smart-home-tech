package ru.yandex.practicum.gateway.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureWebTestClient
class ApiGatewaySecurityConfigTest {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void catalogGet_isPublic() {
        webTestClient.get()
                .uri("/api/products")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void orderCreate_withoutCredentials_isUnauthorized() {
        webTestClient.post()
                .uri("/api/orders")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().valueMatches(HttpHeaders.WWW_AUTHENTICATE, "Basic .*");
    }

    @Test
    void orderCreate_withUserCredentials_passesSecurity() {
        webTestClient.post()
                .uri("/api/orders")
                .headers(headers -> headers.setBasicAuth("ivan", "ivan"))
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void productWrite_withUserCredentials_isForbidden() {
        webTestClient.post()
                .uri("/api/products")
                .headers(headers -> headers.setBasicAuth("ivan", "ivan"))
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void productWrite_withAdminCredentials_passesSecurity() {
        webTestClient.post()
                .uri("/api/products")
                .headers(headers -> headers.setBasicAuth("anna", "anna"))
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void orderList_withUserCredentials_isForbidden() {
        webTestClient.get()
                .uri("/api/orders")
                .headers(headers -> headers.setBasicAuth("ivan", "ivan"))
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void orderList_withAdminCredentials_passesSecurity() {
        webTestClient.get()
                .uri("/api/orders")
                .headers(headers -> headers.setBasicAuth("anna", "anna"))
                .exchange()
                .expectStatus().isOk();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/unknown", "/api/products/unknown", "/api/orders/unknown",
            "/discovery-server/v3/api-docs"})
    void unknownRoute_withAdminCredentials_isForbidden(String path) {
        webTestClient.get()
                .uri(path)
                .headers(headers -> headers.setBasicAuth("anna", "anna"))
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void unsupportedMethod_withAdminCredentials_isForbidden() {
        webTestClient.delete()
                .uri("/api/products/1")
                .headers(headers -> headers.setBasicAuth("anna", "anna"))
                .exchange()
                .expectStatus().isForbidden();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/orders/1", "/api/orders/by-email?email=ivan@example.com"})
    void orderRead_withUserCredentials_passesSecurity(String path) {
        webTestClient.get()
                .uri(path)
                .headers(headers -> headers.setBasicAuth("ivan", "ivan"))
                .exchange()
                .expectStatus().isOk();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/categories", "/api/inventory", "/product-service/v3/api-docs",
            "/inventory-service/swagger-ui/index.html", "/order-service/v3/api-docs.yaml"})
    void publicRoute_withoutCredentials_passesSecurity(String path) {
        webTestClient.get()
                .uri(path)
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void orderCreate_withWrongPassword_isUnauthorized() {
        webTestClient.post()
                .uri("/api/orders")
                .headers(headers -> headers.setBasicAuth("ivan", "wrong"))
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void corsPreflight_isPublic() {
        webTestClient.options()
                .uri("http://localhost/api/orders")
                .header(HttpHeaders.ORIGIN, "http://localhost:8443")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:8443")
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, "Authorization");
    }

    @Test
    void forbiddenCrossOriginRequest_keepsCorsHeaders() {
        webTestClient.get()
                .uri("http://localhost/api/orders")
                .header(HttpHeaders.ORIGIN, "http://localhost:8443")
                .headers(headers -> headers.setBasicAuth("ivan", "ivan"))
                .exchange()
                .expectStatus().isForbidden()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:8443");
    }

    @TestConfiguration
    static class TestBackendConfig {

        @Bean
        RouteLocator testBackendRoutes(RouteLocatorBuilder builder) {
            return builder.routes()
                    .route("test-backend", route -> route
                            .path("/**")
                            .filters(filter -> filter.filter((exchange, chain) -> {
                                exchange.getResponse().setStatusCode(HttpStatus.OK);
                                return exchange.getResponse().setComplete();
                            }))
                            .uri("no://op"))
                    .build();
        }
    }
}
