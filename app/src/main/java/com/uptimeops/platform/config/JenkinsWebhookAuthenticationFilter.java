
package com.uptimeops.platform.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

public class JenkinsWebhookAuthenticationFilter
        extends OncePerRequestFilter {

    private final String webhookSecret;

    public JenkinsWebhookAuthenticationFilter(
            String webhookSecret) {

        if (webhookSecret == null ||
                webhookSecret.length() < 32) {

            throw new IllegalArgumentException(
                    "Jenkins webhook secret must contain "
                    + "at least 32 characters"
            );
        }

        this.webhookSecret = webhookSecret;
    }

    @Override
    protected void doFilterInternal(

            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)

            throws ServletException, IOException {

        String suppliedSecret =
                request.getHeader("X-UptimeOps-Webhook-Secret");

        if (suppliedSecret == null ||
                !MessageDigest.isEqual(

                        webhookSecret.getBytes(
                                StandardCharsets.UTF_8),

                        suppliedSecret.getBytes(
                                StandardCharsets.UTF_8)
                )) {

            response.setStatus(
                    HttpServletResponse.SC_UNAUTHORIZED
            );

            response.setContentType("application/json");

            response.getWriter().write(
                    "{\"error\":\"Invalid webhook credentials\"}"
            );

            return;
        }

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(

                        "jenkins-webhook",

                        null,

                        List.of(
                            new SimpleGrantedAuthority(
                                "ROLE_JENKINS"
                            )
                        )
                );

        SecurityContext context =
                SecurityContextHolder.createEmptyContext();

        context.setAuthentication(authentication);

        SecurityContextHolder.setContext(context);

        try {

            filterChain.doFilter(request, response);

        } finally {

            SecurityContextHolder.clearContext();
        }
    }
}
