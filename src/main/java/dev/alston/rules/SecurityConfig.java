package dev.alston.rules;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Role model:
 *   VIEWER - read rule sets
 *   AUTHOR - VIEWER + edit the challenger and run comparisons
 *   ADMIN  - AUTHOR + promote the challenger to champion
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable()) // stateless JSON API with basic auth, no browser session
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/rules/**").hasAnyRole("VIEWER", "AUTHOR", "ADMIN")
                        .requestMatchers("/rules/promote").hasRole("ADMIN")
                        .requestMatchers("/rules/**").hasAnyRole("AUTHOR", "ADMIN")
                        .anyRequest().denyAll())
                .httpBasic(Customizer.withDefaults())
                .build();
    }

    // ponytail: demo users in memory with {noop} passwords; replace with an OIDC provider (e.g. Okta) mapping groups to these roles.
    @Bean
    UserDetailsService users() {
        return new InMemoryUserDetailsManager(
                User.withUsername("viewer").password("{noop}viewer").roles("VIEWER").build(),
                User.withUsername("author").password("{noop}author").roles("AUTHOR").build(),
                User.withUsername("admin").password("{noop}admin").roles("ADMIN").build());
    }
}
