package com.example.activityplatform.common.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.Encoders;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.Map;
import java.util.Objects;

/**
 * JWT 创建与解析工具。
 * <p>
 * 密钥参数必须是 Base64 编码后的 HMAC 密钥，且至少包含 256 位随机数据；
 * 不要将生产密钥写入源码或提交到版本库。
 */
public final class JwtUtil {

    private JwtUtil() {
    }

    /**
     * 创建带过期时间的签名 JWT。
     *
     * @param base64SecretKey Base64 编码的 HMAC 密钥
     * @param ttlMillis       有效期（毫秒），必须大于 0
     * @param claims          JWT 自定义声明
     * @return 签名后的 JWT
     */
    public static String createJWT(String base64SecretKey, long ttlMillis, Map<String, Object> claims) {
        if (ttlMillis <= 0) {
            throw new IllegalArgumentException("JWT 有效期必须大于 0");
        }

        long nowMillis = System.currentTimeMillis();
        Date issuedAt = new Date(nowMillis);
        Date expiration = new Date(Math.addExact(nowMillis, ttlMillis));

        return Jwts.builder()
                .claims(claims == null ? Map.of() : claims)
                .issuedAt(issuedAt)
                .expiration(expiration)
                .signWith(toSigningKey(base64SecretKey))
                .compact();
    }

    /**
     * 验证并解析签名 JWT。签名无效或令牌过期时会抛出 JJWT 异常。
     *
     * @param base64SecretKey Base64 编码的 HMAC 密钥
     * @param token           JWT 字符串
     * @return 已验证的声明
     */
    public static Claims parseJWT(String base64SecretKey, String token) {
        Objects.requireNonNull(token, "token 不能为空");
        return Jwts.parser()
                .verifyWith(toSigningKey(base64SecretKey))
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 生成一个适用于 HS256 的随机 Base64 密钥，可用于本地开发配置。
     */
    public static String generateSecretKey() {
        return Encoders.BASE64.encode(Jwts.SIG.HS256.key().build().getEncoded());
    }

    private static SecretKey toSigningKey(String base64SecretKey) {
        Objects.requireNonNull(base64SecretKey, "JWT Base64 密钥不能为空");
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(base64SecretKey));
    }
}
