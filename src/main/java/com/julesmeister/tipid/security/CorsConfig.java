package com.julesmeister.tipid.security;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/** Lets the Tipid web app call the GraphQL endpoint from a browser. Only the listed origins are allowed. */
@Configuration
class CorsConfig {

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${tipid.cors.allowed-origins:http://localhost:4200}") String allowedOrigins
    ) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(parseOrigins(allowedOrigins));
        configuration.setAllowedMethods(List.of("POST", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/graphql", configuration);
        return source;
    }

    /** Origins from a comma-separated list. Blank entries and the wildcard are ignored. */
    static List<String> parseOrigins(String raw) {
        List<String> origins = new ArrayList<>();

        if (raw != null) {
            for (String part : raw.split(",")) {
                String origin = part.trim();

                if (!origin.isEmpty() && !origin.equals("*")) {
                    origins.add(origin);
                }
            }
        }

        return origins;
    }
}
