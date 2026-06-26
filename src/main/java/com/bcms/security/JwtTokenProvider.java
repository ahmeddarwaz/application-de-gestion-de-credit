package com.bcms.security;

import com.bcms.entity.Utilisateur;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;

/**
 * JJWT 0.12.x JWT provider — generates and validates HS256 tokens.
 *
 * Threat mitigations:
 *  T-02-01: 30-min expiry via .expiration(now + 1800s)
 *  T-02-02: Jwts.parser().verifyWith(secretKey) pins HS256, rejects alg:none
 *  T-02-03: @PostConstruct rejects keys < 256 bits with IllegalStateException (fail-fast D-09)
 *  T-02-05: Never log token strings or the secret value
 *
 * FORBIDDEN (JJWT 0.9.x removed APIs — will cause NoSuchMethodError at runtime):
 *  - Jwts.parserBuilder()
 *  - .setSigningKey()
 *  - .parseClaimsJws()
 *  - .getBody()
 *  - signWith(key, SignatureAlgorithm.HS256)  ← deprecated even in 0.12.x
 *
 * All imports are jakarta.* (not javax.*) for annotation-related APIs.
 * javax.crypto.SecretKey is Java standard library (JCE) — not a Jakarta EE API.
 */
@Component
public class JwtTokenProvider {

    private static final Logger log = LoggerFactory.getLogger(JwtTokenProvider.class);

    @Value("${jwt.secret}")
    private String base64Secret;

    @Value("${jwt.expiration-seconds:1800}")
    private long jwtExpirationSeconds;

    private SecretKey secretKey;

    /**
     * Package-private constructor for unit tests — allows direct instantiation without
     * a Spring context. Call init() after construction to initialize the SecretKey.
     * This avoids @SpringBootTest overhead in JwtTokenProviderTest.
     */
    JwtTokenProvider(String base64Secret, long jwtExpirationSeconds) {
        this.base64Secret = base64Secret;
        this.jwtExpirationSeconds = jwtExpirationSeconds;
    }

    /**
     * No-arg constructor required by Spring for @Component instantiation.
     * @Value fields are injected after construction; @PostConstruct runs after injection.
     */
    public JwtTokenProvider() {
        // Spring populates @Value fields before calling @PostConstruct init()
    }

    /**
     * Validate JWT secret length and cache the SecretKey.
     * Fails fast on startup if the secret is shorter than 256 bits (D-09).
     * Running as @PostConstruct ensures @Value injection has completed before this runs.
     */
    @PostConstruct
    public void init() {
        byte[] keyBytes = Decoders.BASE64.decode(base64Secret);
        if (keyBytes.length < 32) { // 32 bytes = 256 bits minimum for HS256
            throw new IllegalStateException(
                    "JWT secret is too short: must be at least 256 bits (32 bytes). " +
                    "Set jwt.secret to a Base64-encoded 256-bit+ key.");
        }
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        log.debug("JwtTokenProvider initialized — key length: {} bytes, expiry: {}s",
                keyBytes.length, jwtExpirationSeconds);
    }

    /**
     * Generate a signed HS256 JWT for the given user.
     *
     * Token structure (D-07, AUTH-02):
     *  - sub: user email
     *  - role: ROLE_CLIENT or ROLE_CHARGE
     *  - iat: now
     *  - exp: now + jwtExpirationSeconds (default 1800s = 30 min)
     *
     * JJWT infers HS256 from the SecretKey type — do NOT pass SignatureAlgorithm explicitly.
     */
    public String generateToken(Utilisateur user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getEmail())
                .claim("role", user.getRole().name()) // D-07: role in token (AUTH-02)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(jwtExpirationSeconds))) // 1800s = 30 min
                .signWith(secretKey) // JJWT 0.12.x: infers HS256 from SecretKey
                .compact();
    }

    /**
     * Extract the email (subject) from a token.
     * Throws JwtException if the token is invalid or expired (caller catches in validateToken).
     */
    public String extractEmail(String token) {
        return extractAllClaims(token).getSubject();
    }

    /**
     * Validate a token — returns false for expired, tampered, or malformed tokens.
     * Never logs the token string (T-02-05).
     *
     * Returns true only when extractAllClaims completes without exception.
     */
    public boolean validateToken(String token) {
        try {
            extractAllClaims(token); // throws on invalid/expired/tampered
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            // Return false for any JWT error; specific cause is not exposed to caller
            // (prevents information disclosure about why validation failed — T-02-05)
            return false;
        }
    }

    /**
     * Parse and verify the token signature, returning the Claims payload.
     *
     * JJWT 0.12.x API (do NOT use 0.9.x equivalents):
     *  Jwts.parser()            ← NOT Jwts.parserBuilder()
     *  .verifyWith(secretKey)   ← NOT .setSigningKey()
     *  .parseSignedClaims(t)    ← NOT .parseClaimsJws()
     *  .getPayload()            ← NOT .getBody()
     *
     * Throws JwtException subclasses on any validation failure:
     *  ExpiredJwtException, MalformedJwtException, SignatureException, etc.
     */
    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
