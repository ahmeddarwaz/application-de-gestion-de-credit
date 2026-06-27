package com.bcms.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Isolated PasswordEncoder configuration bean.
 *
 * Why a separate config? Declaring PasswordEncoder inside SecurityConfig creates a
 * BeanCurrentlyInCreationException circular dependency:
 *   SecurityConfig → DaoAuthenticationProvider → PasswordEncoder (in SecurityConfig) → SecurityConfig
 *
 * Moving the PasswordEncoder bean to its own @Configuration class breaks this cycle because
 * Spring can satisfy the PasswordEncoder dependency from PasswordConfig independently of
 * SecurityConfig initialization (RESEARCH Pitfall 4, AUTH-04).
 *
 * Work factor: 12 in production (AUTH-04), overridden to 10 in the dev profile via
 * application-dev.yml to avoid multi-second BCrypt delays during startup seeding.
 * NOT DelegatingPasswordEncoder — Phase 1 schema stores raw BCrypt hashes without the
 * {bcrypt} prefix, so the delegating encoder would fail to match them.
 */
@Configuration
public class PasswordConfig {

    @Value("${bcrypt.strength:12}")
    private int bcryptStrength;

    /**
     * BCrypt password encoder.
     *
     * Strength is 12 by default (AUTH-04 requirement). The dev profile overrides it to 10
     * via bcrypt.strength in application-dev.yml to keep startup seeding fast on dev machines.
     * Isolated here to avoid circular dependency with SecurityConfig (RESEARCH Pitfall 4).
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(bcryptStrength);
    }
}
