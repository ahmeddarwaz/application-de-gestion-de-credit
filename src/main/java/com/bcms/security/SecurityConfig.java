package com.bcms.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Spring Security 6 stateless filter chain configuration.
 *
 * Key decisions enforced here:
 *  D-10: Public-route allowlist — /api/v1/auth/login, /api/v1/auth/register, Swagger, actuator/health
 *  D-11: RFC 7807 error handlers — JwtAuthenticationEntryPoint (401), JwtAccessDeniedHandler (403)
 *  D-12: @EnableMethodSecurity(prePostEnabled=true) activates @PreAuthorize for Phase 3+ role checks
 *  AUTH-03: All non-public routes require a valid Bearer JWT — anyRequest().authenticated()
 *  AUTH-04: BCryptPasswordEncoder(12) provided by PasswordConfig (NOT declared here to avoid
 *           BeanCurrentlyInCreationException circular dependency — RESEARCH Pitfall 4)
 *
 * Does NOT extend WebSecurityConfigurerAdapter — removed in Spring Security 6 (CLAUDE.md).
 * Uses jakarta.* imports throughout (not javax.*) per CLAUDE.md constraints.
 *
 * PasswordEncoder bean is NOT declared here — it lives in PasswordConfig to break the
 * SecurityConfig → DaoAuthenticationProvider → PasswordEncoder → SecurityConfig cycle.
 */
@Configuration
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtFilter;
    private final JwtAuthenticationEntryPoint entryPoint;
    private final JwtAccessDeniedHandler deniedHandler;

    /**
     * Constructor injection avoids @Autowired field injection and prevents circular dependency
     * issues (RESEARCH Pitfall 4). JwtAuthenticationFilter is injected here; it does not
     * reference SecurityConfig, so no cycle.
     */
    public SecurityConfig(JwtAuthenticationFilter jwtFilter,
                          JwtAuthenticationEntryPoint entryPoint,
                          JwtAccessDeniedHandler deniedHandler) {
        this.jwtFilter = jwtFilter;
        this.entryPoint = entryPoint;
        this.deniedHandler = deniedHandler;
    }

    /**
     * Primary security filter chain bean.
     *
     * Configuration:
     *  - CSRF disabled: stateless JWT API uses no session cookie (T-02-10)
     *  - STATELESS session: no HttpSession created or used
     *  - Public routes (D-10): POST /api/v1/auth/{login,register}, swagger, actuator/health
     *  - All other routes require authentication (AUTH-03)
     *  - 401/403 handlers: ProblemDetail RFC 7807 format (D-11)
     *  - JWT filter runs before UsernamePasswordAuthenticationFilter
     *
     * @param http HttpSecurity DSL builder
     * @return built SecurityFilterChain
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)                    // T-02-10: no CSRF on stateless API
                .sessionManagement(sm ->
                        sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/auth/login",
                                "/api/v1/auth/register").permitAll()      // D-10: auth endpoints open
                        .requestMatchers(
                                "/swagger-ui/**",
                                "/v3/api-docs/**",
                                "/actuator/health").permitAll()           // D-10: docs and health open
                        .anyRequest().authenticated())                    // AUTH-03: everything else secured
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(entryPoint)            // D-11: 401 ProblemDetail
                        .accessDeniedHandler(deniedHandler))             // D-11: 403 ProblemDetail
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    /**
     * Exposes the AuthenticationManager bean for use by AuthService.login() (Plan 03).
     * Obtained from Spring's AuthenticationConfiguration to avoid re-configuring a new manager.
     */
    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    /**
     * DaoAuthenticationProvider wires UtilisateurDetailsService and PasswordEncoder together.
     *
     * PasswordEncoder is injected as a method parameter (provided by PasswordConfig bean) —
     * NOT declared as a bean in this class. This is the key circular-dependency prevention
     * strategy described in RESEARCH Pitfall 4.
     *
     * @param uds UtilisateurDetailsService (loads user by email)
     * @param pe  PasswordEncoder from PasswordConfig (BCrypt factor 12)
     * @return configured DaoAuthenticationProvider
     */
    @Bean
    public DaoAuthenticationProvider authenticationProvider(
            UtilisateurDetailsService uds, PasswordEncoder pe) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(uds);
        provider.setPasswordEncoder(pe);
        return provider;
    }
}
