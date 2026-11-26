package com.panasiuk.pidkati.security.jwt.impl;

import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.security.jwt.JwtTokenService;
import com.panasiuk.pidkati.service.users.UserPasswordCredentials;
import com.panasiuk.pidkati.service.users.UserProfileCompletion;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Implementation of JWT token service.
 * 
 * @author Denys Panasiuk, denys.panasiuk@media-sol.com, MEDIA SOLUTIONS
 */
@Service
public class JwtTokenServiceImpl implements JwtTokenService {
    
    private final SecretKey key;
    private final long accessTtlSeconds;

    public JwtTokenServiceImpl(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.access-ttl-seconds}") long accessTtlSeconds
    ) {
        // For HS256, key must be at least 256 bits (32 bytes)
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtlSeconds = accessTtlSeconds;
    }

    @Override
    public String generateAccessToken(User user) {
        return generateAccessToken(user, null);
    }

    @Override
    public String generateAccessToken(User user, String deviceId) {
        Instant now = Instant.now();
        Instant exp = now.plusSeconds(accessTtlSeconds);

        Map<String, Object> claims = new HashMap<>();
        claims.put(Claims.SUBJECT, user.getLogin());
        claims.put("email", user.getEmail());
        claims.put("roles", user.getRoles());
        claims.put("active", user.isActive());
        claims.put("firstName", user.getFirstName());
        claims.put("lastName", user.getLastName());
        if (deviceId != null && !deviceId.isBlank()) {
            claims.put("deviceId", deviceId);
        }
        claims.put("passwordCredentialsEnabled", UserPasswordCredentials.isEnabled(user));
        claims.put("profileSetupComplete", UserProfileCompletion.isComplete(user));
        String workspaceId = resolveBookslotWorkspaceId(user);
        if (workspaceId != null && !workspaceId.isBlank()) {
            claims.put("workspaceId", workspaceId);
        }
        String hostLabel = resolveBookslotHostLabel(user);
        if (hostLabel != null && !hostLabel.isBlank()) {
            claims.put("hostLabel", hostLabel);
        }

        return Jwts.builder()
                .claims(claims)
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    private static String resolveBookslotWorkspaceId(User user) {
        if (user.getParameters() == null) {
            return null;
        }
        Object v = user.getParameters().get("workspaceId");
        if (v == null) {
            v = user.getParameters().get("bookslotWorkspaceId");
        }
        return v == null ? null : String.valueOf(v).trim();
    }

    private static String resolveBookslotHostLabel(User user) {
        if (user.getParameters() == null) {
            return null;
        }
        Object v = user.getParameters().get("hostLabel");
        return v == null ? null : String.valueOf(v).trim();
    }

    @Override
    public boolean isValid(String token) {
        try {
            Jws<Claims> jws = parse(token);
            Date exp = jws.getPayload().getExpiration();
            return exp != null && exp.after(new Date());
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    @Override
    public String getLogin(String token) {
        Claims claims = parse(token).getPayload();
        String subject = claims.getSubject();
        if (subject != null) return subject;
        return claims.get(Claims.SUBJECT, String.class);
    }

    @Override
    public List<String> getRoles(String token) {
        Claims claims = parse(token).getPayload();
        Object raw = claims.get("roles");
        if (raw instanceof Collection<?> col) {
            return col.stream().map(Object::toString).collect(Collectors.toList());
        }
        return Collections.emptyList();
    }

    @Override
    public String getDeviceId(String token) {
        Claims claims = parse(token).getPayload();
        return claims.get("deviceId", String.class);
    }

    private Jws<Claims> parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token);
    }
}

