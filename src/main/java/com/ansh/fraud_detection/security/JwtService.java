package com.ansh.fraud_detection.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import javax.crypto.SecretKey;
import java.util.Date;

@Service
public class JwtService {
    @Value("${app.jwt.secret}") private String secret;
    @Value("${app.jwt.expiration}") private long expiration;
    private SecretKey signingKey;

    @PostConstruct
    void validateConfiguration() {
        if (expiration <= 0) throw new IllegalStateException("JWT expiration must be positive");
        try {
            byte[] bytes = Decoders.BASE64.decode(secret);
            if (bytes.length < 32) throw new IllegalStateException("JWT_SECRET must decode to at least 32 random bytes (256 bits)");
            signingKey = Keys.hmacShaKeyFor(bytes);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("JWT_SECRET must be a valid Base64-encoded key of at least 256 bits", ex);
        }
    }
    private SecretKey getSigningKey() { return signingKey; }
    public String generateToken(String username, String role) {
        Date now = new Date();
        return Jwts.builder().subject(username).claim("role", role).issuedAt(now)
                .expiration(new Date(now.getTime() + expiration)).signWith(getSigningKey()).compact();
    }
    public Claims extractClaims(String token) {
        return Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload();
    }
    public String extractUsername(String token) { return extractClaims(token).getSubject(); }
    public boolean isTokenValid(String token, String username) {
        Claims claims = extractClaims(token);
        return claims.getSubject().equals(username) && claims.getExpiration() != null
                && claims.getExpiration().after(new Date());
    }
}
