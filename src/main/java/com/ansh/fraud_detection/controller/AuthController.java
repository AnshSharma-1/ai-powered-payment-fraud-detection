
package com.ansh.fraud_detection.controller;

import com.ansh.fraud_detection.security.UserService;
import com.ansh.fraud_detection.security.AppUser;
import com.ansh.fraud_detection.security.JwtService;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Value;

import com.ansh.fraud_detection.dto.LoginRequest;
import com.ansh.fraud_detection.dto.LoginResponse;

import java.util.Set;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    @Value("${app.jwt.expiration}")
    private long jwtExpiration;

    public AuthController(
            UserService userService,
            AuthenticationManager authenticationManager,
            JwtService jwtService) {

        this.userService = userService;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    private boolean isValidPassword(String password) {

        return password != null
                && password.length() >= 8
                && password.getBytes(StandardCharsets.UTF_8).length <= 72
                && password.matches(".*[A-Z].*")
                && password.matches(".*[a-z].*")
                && password.matches(".*\\d.*")
                && password.matches(".*[^a-zA-Z0-9].*");
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public String registerUser(@RequestBody AppUser user) {

        if (user.getUsername() == null || user.getUsername().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Username is required");
        }

        if (!isValidPassword(user.getPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must contain 8-72 UTF-8 bytes, uppercase, lowercase, digit and special character");
        }

        userService.registerUser(
                user.getUsername(),
                user.getPassword(),
                "CUSTOMER"
        );

        return "Customer registered successfully";
    }

    @PostMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public String createPrivilegedUser(@RequestBody AppUser user) {

        if (user.getUsername() == null || user.getUsername().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Username is required");
        }

        if (!isValidPassword(user.getPassword())
                || user.getRole() == null
                || !Set.of("REVIEWER", "ADMIN").contains(user.getRole())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid password or role");
        }

        userService.registerUser(
                user.getUsername(),
                user.getPassword(),
                user.getRole()
        );

        return "Privileged user created successfully";
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request) {

        if (request == null || request.username() == null || request.password() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Username and password are required");
        }

        Authentication authentication =
                authenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(
                                request.username().toLowerCase(Locale.ROOT),
                                request.password()
                        )
                );

        String username = authentication.getName();

        String role = authentication.getAuthorities()
                .stream()
                .map(authority -> authority.getAuthority())
                .findFirst()
                .orElseThrow()
                .replaceFirst("^ROLE_", "");

        String token = jwtService.generateToken(username, role);

        return new LoginResponse(
                token,
                "Bearer",
                TimeUnit.MILLISECONDS.toSeconds(jwtExpiration)
        );
    }
}
