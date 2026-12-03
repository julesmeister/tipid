package com.julesmeister.tipid.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

class CorsConfigTest {

    @Test
    void allowsOnlyTheListedOriginsMethodsAndHeaders() {
        UrlBasedCorsConfigurationSource source = (UrlBasedCorsConfigurationSource)
                new CorsConfig().corsConfigurationSource("http://localhost:4200, https://app.example.com");
        CorsConfiguration configuration = source.getCorsConfigurations().get("/graphql");

        assertEquals(List.of("http://localhost:4200", "https://app.example.com"), configuration.getAllowedOrigins());
        assertEquals(List.of("POST", "OPTIONS"), configuration.getAllowedMethods());
        assertEquals(List.of("Authorization", "Content-Type"), configuration.getAllowedHeaders());
        assertNotEquals(Boolean.TRUE, configuration.getAllowCredentials());
    }

    @Test
    void ignoresTheWildcardAndBlankEntries() {
        assertEquals(List.of("http://localhost:4200"), CorsConfig.parseOrigins(" * , ,http://localhost:4200"));
    }

    @Test
    void anEmptyListAllowsNoOrigin() {
        assertTrue(CorsConfig.parseOrigins(" , ").isEmpty());
    }
}
