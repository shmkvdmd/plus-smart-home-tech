package ru.yandex.practicum.gateway.security;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.gateway.config.GlobalCorsProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.userdetails.MapReactiveUserDetailsService;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.HttpBasicServerAuthenticationEntryPoint;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebFluxSecurity
@EnableConfigurationProperties(GatewaySecurityProperties.class)
public class GatewaySecurityConfig {

    private static final String DOCUMENTED_SERVICE = "/{service:product-service|inventory-service|order-service}";

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(
            ServerHttpSecurity http, GlobalCorsProperties gatewayCorsProperties
    ) {
        UrlBasedCorsConfigurationSource corsSource = new UrlBasedCorsConfigurationSource();
        gatewayCorsProperties.getCorsConfigurations().forEach(corsSource::registerCorsConfiguration);

        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(cors -> cors.configurationSource(corsSource))
                .httpBasic(Customizer.withDefaults())
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .requestCache(cache -> cache.disable())
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(
                        new HttpBasicServerAuthenticationEntryPoint()))
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .pathMatchers(HttpMethod.GET,
                                DOCUMENTED_SERVICE + "/swagger-ui.html",
                                DOCUMENTED_SERVICE + "/swagger-ui/**",
                                DOCUMENTED_SERVICE + "/v3/api-docs",
                                DOCUMENTED_SERVICE + "/v3/api-docs.yaml",
                                DOCUMENTED_SERVICE + "/v3/api-docs/**"
                        ).permitAll()
                        .pathMatchers(HttpMethod.GET,
                                "/api/products", "/api/products/{id:[0-9]+}",
                                "/api/products/category/{categoryId:[0-9]+}", "/api/products/search",
                                "/api/categories", "/api/categories/{id:[0-9]+}",
                                "/api/inventory", "/api/inventory/{productId:[0-9]+}"
                        ).permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/orders/by-email", "/api/orders/{id:[0-9]+}")
                        .hasRole("USER")
                        .pathMatchers(HttpMethod.POST, "/api/orders").hasRole("USER")
                        .pathMatchers(HttpMethod.GET, "/api/orders").hasRole("ADMIN")
                        .pathMatchers(HttpMethod.POST,
                                "/api/products", "/api/categories", "/api/inventory", "/api/inventory/reserve"
                        ).hasRole("ADMIN")
                        .pathMatchers(HttpMethod.PATCH, "/api/products/{id:[0-9]+}").hasRole("ADMIN")
                        .pathMatchers(HttpMethod.PUT, "/api/inventory").hasRole("ADMIN")
                        .anyExchange().denyAll())
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public MapReactiveUserDetailsService mapReactiveUserDetailsService(GatewaySecurityProperties properties,
                                                                        PasswordEncoder passwordEncoder) {
        UserDetails[] users = properties.users().stream()
                .map(account -> User.withUsername(account.username())
                        .password(passwordEncoder.encode(account.password()))
                        .roles(account.roles().toArray(String[]::new))
                        .build())
                .toArray(UserDetails[]::new);
        return new MapReactiveUserDetailsService(users);
    }
}
