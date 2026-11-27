package com.example.activityplatform.gateway.filter;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.common.constant.InternalHeaders;
import com.example.activityplatform.enumeration.UserStatus;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

/**
 * 网关全局认证、权限与内部头清洗过滤器。
 */
@Component
public class GatewayAuthFilter implements GlobalFilter, Ordered {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String USER_STATUS_KEY_PREFIX = "user:status:";

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final String jwtSecret;

    public GatewayAuthFilter(ReactiveStringRedisTemplate redisTemplate,
                             ObjectMapper objectMapper,
                             @Value("${app.jwt.secret:}") String jwtSecret) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.jwtSecret = jwtSecret;
    }

    /**
     * 拦截内部路径、清洗外部伪造请求头、放行白名单、校验 JWT 与账号状态并透传可信身份头。
     */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        HttpMethod method = request.getMethod();

        if (path.startsWith("/internal/")) {
            return writeError(exchange.getResponse(), HttpStatus.FORBIDDEN, "FORBIDDEN");
        }

        String requestId = request.getHeaders().getFirst(InternalHeaders.REQUEST_ID);
        if (requestId == null || requestId.isBlank()) {
            requestId = UUID.randomUUID().toString();
        }
        final String finalRequestId = requestId;

        if (isPublicEndpoint(method, path)) {
            ServerHttpRequest sanitized = sanitizeRequest(request, null, null, finalRequestId);
            return chain.filter(exchange.mutate().request(sanitized).build());
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            return writeError(exchange.getResponse(), HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
        }

        String token = authHeader.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty() || jwtSecret == null || jwtSecret.isBlank()) {
            return writeError(exchange.getResponse(), HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
        }

        String userId;
        String roleCode;
        try {
            Claims claims = parseToken(token);
            userId = claims.getSubject();
            roleCode = claims.get("role", String.class);
            if (claims.getExpiration() == null || userId == null || userId.isBlank()
                    || roleCode == null || roleCode.isBlank()) {
                return writeError(exchange.getResponse(), HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
            }
            Long.parseLong(userId);
        } catch (JwtException | IllegalArgumentException exception) {
            return writeError(exchange.getResponse(), HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
        }

        if (path.startsWith("/api/v1/admin/") && !"ADMIN".equals(roleCode)) {
            return writeError(exchange.getResponse(), HttpStatus.FORBIDDEN, "FORBIDDEN");
        }

        return checkUserNotBanned(userId)
                .flatMap(notBanned -> {
                    if (!notBanned) {
                        return writeError(exchange.getResponse(), HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
                    }
                    ServerHttpRequest mutated = sanitizeRequest(request, userId, roleCode, finalRequestId);
                    return chain.filter(exchange.mutate().request(mutated).build());
                });
    }

    /**
     * 最高优先级执行，确保在路由转发前完成安全校验与请求头清洗。
     */
    @Override
    public int getOrder() {
        return -100;
    }

    /**
     * 判断当前请求是否属于无需认证的公开接口白名单。
     */
    boolean isPublicEndpoint(HttpMethod method, String path) {
        if (method == HttpMethod.OPTIONS) {
            return true;
        }
        if (method == HttpMethod.POST
                && ("/api/v1/auth/login".equals(path) || "/api/v1/auth/register".equals(path))) {
            return true;
        }
        if (method == HttpMethod.GET) {
            if ("/api/v1/categories".equals(path)
                    || "/api/v1/activities".equals(path)
                    || "/actuator/health".equals(path)) {
                return true;
            }
            if (path.startsWith("/api/v1/activities/")) {
                String suffix = path.substring("/api/v1/activities/".length());
                return !suffix.isEmpty() && !suffix.contains("/");
            }
        }
        return false;
    }

    private Mono<Boolean> checkUserNotBanned(String userId) {
        return redisTemplate.opsForValue()
                .get(USER_STATUS_KEY_PREFIX + userId)
                .map(status -> !UserStatus.BANNED.name().equalsIgnoreCase(status))
                .defaultIfEmpty(true)
                .onErrorReturn(true);
    }

    private Claims parseToken(String token) {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private ServerHttpRequest sanitizeRequest(ServerHttpRequest request,
                                              String userId,
                                              String roleCode,
                                              String requestId) {
        return request.mutate()
                .headers(headers -> {
                    headers.remove(InternalHeaders.USER_ID);
                    headers.remove(InternalHeaders.USER_ROLE);
                    headers.remove(InternalHeaders.INTERNAL_CALL);
                    headers.set(InternalHeaders.REQUEST_ID, requestId);
                    if (userId != null) {
                        headers.set(InternalHeaders.USER_ID, userId);
                    }
                    if (roleCode != null) {
                        headers.set(InternalHeaders.USER_ROLE, roleCode);
                    }
                })
                .build();
    }

    private Mono<Void> writeError(ServerHttpResponse response, HttpStatus status, String message) {
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(Result.error(message));
        } catch (Exception exception) {
            body = ("{\"code\":0,\"msg\":\"" + message + "\",\"data\":null}")
                    .getBytes(StandardCharsets.UTF_8);
        }
        DataBuffer buffer = response.bufferFactory().wrap(body);
        return response.writeWith(Mono.just(buffer));
    }
}
