package com.example.activityplatform.gateway.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.activityplatform.common.constant.InternalHeaders;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Encoders;
import io.jsonwebtoken.security.Keys;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

/**
 * GatewayAuthFilter 核心安全规则单元测试。
 */
class GatewayAuthFilterTest {

    private ReactiveStringRedisTemplate redisTemplate;
    private ReactiveValueOperations<String, String> valueOps;
    private GatewayAuthFilter filter;
    private String base64Secret;
    private SecretKey secretKey;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redisTemplate = mock(ReactiveStringRedisTemplate.class);
        valueOps = mock(ReactiveValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);

        secretKey = Jwts.SIG.HS256.key().build();
        base64Secret = Encoders.BASE64.encode(secretKey.getEncoded());
        filter = new GatewayAuthFilter(redisTemplate, new ObjectMapper(), base64Secret);
    }

    @Test
    void shouldBlockInternalPathsWithForbidden() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/internal/v1/users/1/status").build());
        GatewayFilterChain chain = ex -> Mono.empty();

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void shouldAllowPublicActivityDetailAndStripForgedHeaders() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/activities/123")
                        .header(InternalHeaders.USER_ID, "999")
                        .header(InternalHeaders.USER_ROLE, "ADMIN")
                        .header(InternalHeaders.INTERNAL_CALL, "true")
                        .build());
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwarded.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(forwarded.get()).isNotNull();
        HttpHeaders headers = forwarded.get().getRequest().getHeaders();
        assertThat(headers.getFirst(InternalHeaders.USER_ID)).isNull();
        assertThat(headers.getFirst(InternalHeaders.USER_ROLE)).isNull();
        assertThat(headers.getFirst(InternalHeaders.INTERNAL_CALL)).isNull();
        assertThat(headers.getFirst(InternalHeaders.REQUEST_ID)).isNotBlank();
    }

    @Test
    void shouldRejectProtectedEndpointWithoutToken() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/users/me").build());
        GatewayFilterChain chain = ex -> Mono.empty();

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldRejectNonAdminAccessingAdminPath() {
        String userToken = createToken("10", "USER");
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                        .build());
        GatewayFilterChain chain = ex -> Mono.empty();

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void shouldRejectBannedUserFromRedis() {
        String userToken = createToken("10", "USER");
        when(valueOps.get("user:status:10")).thenReturn(Mono.just("BANNED"));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                        .build());
        GatewayFilterChain chain = ex -> Mono.empty();

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldForwardValidTokenAndInjectTrustedHeaders() {
        String adminToken = createToken("1", "ADMIN");
        when(valueOps.get("user:status:1")).thenReturn(Mono.just("ACTIVE"));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header(InternalHeaders.USER_ID, "999")
                        .build());
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwarded.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(forwarded.get()).isNotNull();
        HttpHeaders headers = forwarded.get().getRequest().getHeaders();
        assertThat(headers.getFirst(InternalHeaders.USER_ID)).isEqualTo("1");
        assertThat(headers.getFirst(InternalHeaders.USER_ROLE)).isEqualTo("ADMIN");
        assertThat(headers.getFirst(InternalHeaders.REQUEST_ID)).isNotBlank();
    }

    private String createToken(String userId, String role) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .claims(Map.of("sub", userId, "role", role))
                .issuedAt(new Date(now))
                .expiration(new Date(now + 3600_000L))
                .signWith(Keys.hmacShaKeyFor(secretKey.getEncoded()))
                .compact();
    }
}
