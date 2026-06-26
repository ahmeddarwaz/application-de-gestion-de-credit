package com.bcms.auth;

import com.bcms.auth.dto.AuthResponse;
import com.bcms.auth.dto.LoginRequest;
import com.bcms.auth.dto.RegisterRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for public authentication endpoints.
 *
 * Public routes (allowed without JWT per SecurityConfig D-10):
 *  POST /api/v1/auth/login    — authenticate an existing user
 *  POST /api/v1/auth/register — create a new Client account (D-13)
 *
 * All business logic is delegated to AuthService.
 * @Valid triggers bean validation on the request body before the handler runs;
 * MethodArgumentNotValidException (→ 400) is handled by GlobalExceptionHandler.
 *
 * Constructor injection only (no @Autowired field).
 * All imports are jakarta.* (never javax.*).
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Authenticate a user with email + password credentials.
     *
     * On success: returns 200 OK with { token, type, expiresIn, role } (D-07).
     * On bad credentials: AuthenticationManager throws AuthenticationException → 401.
     *
     * @param request validated login credentials
     * @return 200 with AuthResponse
     */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    /**
     * Register a new Client account.
     *
     * On success: returns 201 Created with an immediately usable JWT (D-13, AUTH-01).
     * On duplicate email: AuthService throws BcmsException → 409 (T-02-15).
     * On validation failure: @Valid triggers → 400 (D-06).
     *
     * @param request validated registration data (email, password, nom, prenom)
     * @return 201 with AuthResponse
     */
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }
}
