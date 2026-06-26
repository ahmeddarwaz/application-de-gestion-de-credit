package com.bcms.security;

import com.bcms.entity.Role;
import com.bcms.entity.Utilisateur;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for JwtTokenProvider — covers AUTH-02 acceptance criteria.
 *
 * No Spring context needed: JwtTokenProvider is instantiated directly via
 * the package-private constructor that accepts base64Secret and expirationSeconds.
 * init() is called explicitly in setUp() to initialize the SecretKey.
 *
 * Test key: 46-byte (368-bit) Base64 secret — above 256-bit minimum.
 * Short expiry (5s) — enough for immediate validation; expired-token test
 * builds an already-expired token via JJWT builder rather than Thread.sleep().
 */
@ExtendWith(MockitoExtension.class)
class JwtTokenProviderTest {

    /** 46 bytes decoded → 368 bits; well above 256-bit HS256 minimum */
    private static final String TEST_SECRET =
            "dGVzdC1zZWNyZXQta2V5LXRoYXQtaXMtYXQtbGVhc3QtMjU2LWJpdHMtbG9uZw==";

    private static final long TEST_EXPIRY_SECONDS = 1800L;

    private JwtTokenProvider jwtTokenProvider;
    private Utilisateur mockUser;

    @BeforeEach
    void setUp() {
        // Instantiate directly without a Spring context — uses package-private constructor
        jwtTokenProvider = new JwtTokenProvider(TEST_SECRET, TEST_EXPIRY_SECONDS);
        jwtTokenProvider.init(); // mimics @PostConstruct lifecycle

        // Utilisateur is abstract — mock it to avoid concrete subclass dependency in this unit test
        // lenient() prevents UnnecessaryStubbingException in tests that don't call generateToken()
        mockUser = mock(Utilisateur.class);
        lenient().when(mockUser.getEmail()).thenReturn("test@bcms.com");
        lenient().when(mockUser.getRole()).thenReturn(Role.ROLE_CLIENT);
    }

    // -----------------------------------------------------------------------
    // AUTH-02: token carries role claim
    // -----------------------------------------------------------------------

    @Test
    void generateToken_containsRoleClaim() {
        String token = jwtTokenProvider.generateToken(mockUser);

        // Parse the token directly to inspect claims
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET));
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        assertThat(claims.get("role", String.class))
                .as("role claim must equal the user's role name (AUTH-02)")
                .isEqualTo(Role.ROLE_CLIENT.name());
    }

    @Test
    void generateToken_subjectIsUserEmail() {
        String token = jwtTokenProvider.generateToken(mockUser);

        String email = jwtTokenProvider.extractEmail(token);

        assertThat(email)
                .as("subject (email) must match the user email used during generation")
                .isEqualTo("test@bcms.com");
    }

    // AUTH-02: expiry is issuedAt + 1800s (within tolerance)
    @Test
    void generateToken_expiryIsWithinExpectedRange() {
        long beforeMs = System.currentTimeMillis();
        String token = jwtTokenProvider.generateToken(mockUser);
        long afterMs = System.currentTimeMillis();

        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET));
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        long issuedAtMs = claims.getIssuedAt().getTime();
        long expirationMs = claims.getExpiration().getTime();
        long actualDurationMs = expirationMs - issuedAtMs;

        // Allow ±2s clock tolerance
        assertThat(actualDurationMs)
                .as("token duration must be approximately 1800s (30 min, AUTH-02)")
                .isBetween(
                        (TEST_EXPIRY_SECONDS - 2) * 1000L,
                        (TEST_EXPIRY_SECONDS + 2) * 1000L);

        // Token expiry must be in the future at the time of generation
        assertThat(expirationMs)
                .as("token expiry must be after the test ran")
                .isGreaterThan(beforeMs);
    }

    // -----------------------------------------------------------------------
    // validateToken — happy path
    // -----------------------------------------------------------------------

    @Test
    void validateToken_freshToken_returnsTrue() {
        String token = jwtTokenProvider.generateToken(mockUser);

        assertThat(jwtTokenProvider.validateToken(token))
                .as("a freshly generated token must validate successfully")
                .isTrue();
    }

    // -----------------------------------------------------------------------
    // validateToken — rejection cases (AUTH-02)
    // -----------------------------------------------------------------------

    /**
     * Build an already-expired token directly (avoids Thread.sleep).
     * The token's expiry is set 60 seconds in the past.
     */
    @Test
    void validateToken_expiredToken_returnsFalse() {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET));
        Instant past = Instant.now().minusSeconds(60);
        String expiredToken = Jwts.builder()
                .subject("expired@bcms.com")
                .issuedAt(Date.from(past.minusSeconds(3600)))
                .expiration(Date.from(past)) // expiry is in the past
                .signWith(key)
                .compact();

        assertThat(jwtTokenProvider.validateToken(expiredToken))
                .as("an expired token must be rejected (AUTH-02)")
                .isFalse();
    }

    /**
     * Tamper with the signature segment — base64url characters replaced.
     * JJWT 0.12.x throws SignatureException for signature mismatch.
     */
    @Test
    void validateToken_tamperedSignature_returnsFalse() {
        String validToken = jwtTokenProvider.generateToken(mockUser);
        // JWT structure: header.payload.signature  — tamper only signature segment
        String[] parts = validToken.split("\\.");
        assertThat(parts).as("JWT must have 3 segments").hasSize(3);

        // Replace last character of signature with a different one to invalidate signature
        String originalSig = parts[2];
        char lastChar = originalSig.charAt(originalSig.length() - 1);
        char replacedChar = (lastChar == 'A') ? 'B' : 'A';
        String tamperedSig = originalSig.substring(0, originalSig.length() - 1) + replacedChar;
        String tamperedToken = parts[0] + "." + parts[1] + "." + tamperedSig;

        assertThat(jwtTokenProvider.validateToken(tamperedToken))
                .as("a token with a tampered signature must be rejected")
                .isFalse();
    }

    /**
     * Completely invalid string — not a JWT at all.
     */
    @Test
    void validateToken_malformedToken_returnsFalse() {
        assertThat(jwtTokenProvider.validateToken("not.a.jwt.token.string"))
                .as("a malformed token string must be rejected")
                .isFalse();
    }

    /**
     * Empty string — must not throw, must return false.
     */
    @Test
    void validateToken_emptyString_returnsFalse() {
        assertThat(jwtTokenProvider.validateToken(""))
                .as("an empty token string must be rejected without exception")
                .isFalse();
    }

    // -----------------------------------------------------------------------
    // extractEmail
    // -----------------------------------------------------------------------

    @Test
    void extractEmail_returnsSubjectFromToken() {
        when(mockUser.getEmail()).thenReturn("advisor@bcms.com");
        String token = jwtTokenProvider.generateToken(mockUser);

        String extracted = jwtTokenProvider.extractEmail(token);

        assertThat(extracted)
                .as("extractEmail must return the subject used during token generation")
                .isEqualTo("advisor@bcms.com");
    }
}
