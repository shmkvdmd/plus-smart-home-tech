package ru.yandex.practicum.gateway.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app.security")
public record GatewaySecurityProperties(List<UserAccount> users) {

    public GatewaySecurityProperties {
        if (users == null || users.isEmpty()) {
            throw new IllegalArgumentException("app.security.users must contain at least one user");
        }
        users = List.copyOf(users);
    }

    public record UserAccount(String username, String password, List<String> roles) {

        public UserAccount {
            if (username == null || username.isBlank()) {
                throw new IllegalArgumentException("app.security.users.username must not be blank");
            }
            if (password == null || password.isBlank()) {
                throw new IllegalArgumentException("app.security.users.password must not be blank");
            }
            if (roles == null || roles.isEmpty()) {
                throw new IllegalArgumentException("app.security.users.roles must contain at least one role");
            }
            roles = List.copyOf(roles);
        }
    }
}
