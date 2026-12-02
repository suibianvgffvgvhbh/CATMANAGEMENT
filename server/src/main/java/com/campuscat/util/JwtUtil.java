package com.campuscat.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 工具：access_token(2h) + refresh_token(30d)
 */
@Component
public class JwtUtil {

    private final SecretKey key;
    private final long accessTtl;
    private final long refreshTtl;

    public JwtUtil(@Value("${app.jwt-secret}") String secret,
                   @Value("${app.access-token-ttl}") long accessTtl,
                   @Value("${app.refresh-token-ttl}") long refreshTtl) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        // HS256 至少 256bit，不足则循环填充（仅开发兜底，生产请配置强密钥）
        if (bytes.length < 32) {
            byte[] padded = new byte[32];
            for (int i = 0; i < 32; i++) padded[i] = bytes[i % bytes.length];
            bytes = padded;
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.accessTtl = accessTtl * 1000;
        this.refreshTtl = refreshTtl * 1000;
    }

    public String generateAccessToken(Long userId, Integer role) {
        return build(userId, role, "access", accessTtl);
    }

    public String generateRefreshToken(Long userId, Integer role) {
        return build(userId, role, "refresh", refreshTtl);
    }

    private String build(Long userId, Integer role, String type, long ttl) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("uid", userId);
        claims.put("role", role);
        claims.put("type", type);
        return Jwts.builder()
                .setClaims(claims)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + ttl))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    /** 解析并校验；失败抛异常 */
    public Claims parse(String token) {
        return Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token).getBody();
    }

    public Long getUserId(Claims claims) {
        return claims.get("uid", Long.class);
    }

    public String getType(Claims claims) {
        return claims.get("type", String.class);
    }
}
