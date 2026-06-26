package com.bcms.config;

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
 * Work factor 12 is used (AUTH-04). NOT DelegatingPasswordEncoder — Phase 1 schema stores
 * raw BCrypt hashes without the {bcrypt} prefix, so the delegating encoder would fail to
 * match them.
 */
@Configuration
public class PasswordConfig {

    /**
     * BCrypt password encoder at work factor 12.
     *
     * Work factor 12 satisfies AUTH-04 security requirement (adaptive, salted hashing).
     * Isolated here to avoid circular dependency with SecurityConfig (RESEARCH Pitfall 4).
     *
     * @return BCryptPasswordEncoder with strength 12
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
