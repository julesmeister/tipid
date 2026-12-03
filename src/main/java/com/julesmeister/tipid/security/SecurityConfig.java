package com.julesmeister.tipid.security;

import java.util.HashSet;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http
    ) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(
                                "/graphiql",
                                "/graphiql/**",
                                "/health",
                                "/error"
                        )
                        .permitAll()
                        .requestMatchers("/graphql")
                        .authenticated()
                        .anyRequest()
                        .permitAll()
                )
                .cors(org.springframework.security.config.Customizer.withDefaults())
                .oauth2ResourceServer(resourceServer ->
                        resourceServer.jwt(
                                Customizer.withDefaults()
                        )
                )
                .build();
    }

    @Bean
    JwtDecoder jwtDecoder(
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}")
            String issuer,
            @Value("${tipid.security.allowed-client-ids}")
            String allowedClientIds
    ) {
        NimbusJwtDecoder decoder =
                NimbusJwtDecoder.withIssuerLocation(issuer).build();

        decoder.setJwtValidator(
                tokenValidator(issuer, parseClientIds(allowedClientIds))
        );

        return decoder;
    }

    /** Cognito app client IDs allowed to call the API, from a comma-separated list. */
    static Set<String> parseClientIds(String raw) {
        Set<String> ids = new HashSet<>();

        if (raw != null) {
            for (String part : raw.split(",")) {
                String id = part.trim();

                if (!id.isEmpty()) {
                    ids.add(id);
                }
            }
        }

        if (ids.isEmpty()) {
            throw new IllegalStateException(
                    "tipid.security.allowed-client-ids must list at least one Cognito app client ID."
            );
        }

        return ids;
    }

    /** Accepts only a Cognito access token from this pool, issued to an allowed app client. */
    static OAuth2TokenValidator<Jwt> tokenValidator(String issuer, Set<String> clientIds) {
        OAuth2TokenValidator<Jwt> issuerValidator =
                JwtValidators.createDefaultWithIssuer(issuer);

        OAuth2TokenValidator<Jwt> accessTokenValidator =
                new JwtClaimValidator<>("token_use", "access"::equals);

        OAuth2TokenValidator<Jwt> clientValidator =
                new JwtClaimValidator<String>(
                        "client_id",
                        value -> value != null && clientIds.contains(value)
                );

        return new DelegatingOAuth2TokenValidator<>(
                issuerValidator,
                accessTokenValidator,
                clientValidator
        );
    }
}
