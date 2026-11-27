package com.example.activityplatform.gateway.exception;

import com.example.activityplatform.common.Result;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.webflux.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

/**
 * 网关全局异常处理器，将路由与下游不可用异常统一转换为 Result JSON。
 */
@Component
@Order(-2)
public class GatewayExceptionHandler implements ErrorWebExceptionHandler {

    private final ObjectMapper objectMapper;

    public GatewayExceptionHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 捕获网关异常并写入统一格式的 JSON 错误响应。
     */
    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        ServerHttpResponse response = exchange.getResponse();
        if (response.isCommitted()) {
            return Mono.error(ex);
        }

        HttpStatusCode status = HttpStatus.INTERNAL_SERVER_ERROR;
        String message = "GATEWAY_ERROR";
        if (ex instanceof ResponseStatusException statusException) {
            status = statusException.getStatusCode();
            if (status.value() == HttpStatus.NOT_FOUND.value()) {
                message = "NOT_FOUND";
            } else if (status.value() == HttpStatus.SERVICE_UNAVAILABLE.value()) {
                message = "SERVICE_UNAVAILABLE";
            } else if (status.value() == HttpStatus.TOO_MANY_REQUESTS.value()) {
                message = "TOO_MANY_REQUESTS";
            }
        }

        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(Result.error(message));
        } catch (Exception writeEx) {
            body = ("{\"code\":0,\"msg\":\"" + message + "\",\"data\":null}")
                    .getBytes(StandardCharsets.UTF_8);
        }
        DataBuffer buffer = response.bufferFactory().wrap(body);
        return response.writeWith(Mono.just(buffer));
    }
}
