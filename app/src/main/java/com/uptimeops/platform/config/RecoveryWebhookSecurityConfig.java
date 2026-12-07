
package com.uptimeops.platform.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class RecoveryWebhookSecurityConfig {

    @Bean
    @Order(2)
    public SecurityFilterChain recoveryWebhookFilterChain(
            HttpSecurity http,

            @Value("${uptimeops.security.recovery-webhook-secret}")
            String secret) throws Exception {

        http
            .securityMatcher(
                    "/api/incidents/recovery",
                    "/api/recovery-policy/**")

            .csrf(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .requestCache(AbstractHttpConfigurer::disable)

            .sessionManagement(session ->
                session.sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )

            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/incidents/recovery"
                )
                .hasRole("JENKINS")
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/recovery-policy/**")
                .hasRole("JENKINS")
                .anyRequest().denyAll()
            )

            .addFilterBefore(
                new JenkinsWebhookAuthenticationFilter(secret),
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }
}
