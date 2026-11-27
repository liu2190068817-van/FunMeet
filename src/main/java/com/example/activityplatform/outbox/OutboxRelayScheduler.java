package com.example.activityplatform.outbox;

import com.example.activityplatform.mapper.OutboxEventMapper;
import com.example.activityplatform.pojo.entity.OutboxEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * 事务发件箱后台定时发布器（Outbox Relay）。
 * 定期拉取到期的 PENDING 事件并投递；失败时执行指数退避重试，超过重试上限后转入 DEAD 死信状态。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxRelayScheduler {
    // 批量处理数量
    private static final int BATCH_SIZE = 50;

    private final OutboxEventMapper outboxEventMapper;
    private final OutboxEventPublisher outboxEventPublisher;

    @Value("${app.outbox.relay-enabled:true}")
    private boolean relayEnabled;

    /**
     * 定时轮询(2秒)并投递待处理发件箱事件。
     */
    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:2000}")
    public void scheduledPoll() {
        if (!relayEnabled) {
            return;
        }
        processDueEvents();
    }

    /**
     * 拉取并处理当前一批到期事件（公开方法便于集成测试主动触发验证）。
     *
     * @return 本轮尝试处理的事件数量
     */
    public int processDueEvents() {
        List<OutboxEvent> dueEvents = outboxEventMapper.selectDuePendingEvents(BATCH_SIZE);
        for (OutboxEvent event : dueEvents) {
            dispatchSingleEvent(event);
        }
        return dueEvents.size();
    }

    /**
     * 投递单条事件：成功标记 PROCESSED；失败按指数退避延后重试，超限转 DEAD。
     */
    public void dispatchSingleEvent(OutboxEvent event) {
        try {
            outboxEventPublisher.publish(event);
            outboxEventMapper.markProcessed(event.getId());
        } catch (Exception ex) {
            int nextRetryCount = (event.getRetryCount() == null ? 0 : event.getRetryCount()) + 1;
            int maxRetries = event.getMaxRetries() == null ? 5 : event.getMaxRetries();
            // 异常错误信息截短后再存进数据库，防止超长报错导致写库失败
            String errorMsg = truncateError(ex.getMessage());
            // 达到最大重试次数则转入 DEAD 状态
            if (nextRetryCount >= maxRetries) {
                outboxEventMapper.markDead(event.getId(), nextRetryCount, errorMsg);
                log.error("Outbox event moved to DEAD after {} retries. eventId={}, type={}, error={}",
                        nextRetryCount, event.getEventId(), event.getEventType(), errorMsg);
            } else {
                // 否则按指数退避算法计算下次重试时间，并更新重试计数
                long backoffSeconds = Math.min(300L, 5L * (1L << Math.min(nextRetryCount - 1, 6)));
                LocalDateTime nextRetryAt = LocalDateTime.now(ZoneOffset.UTC).plusSeconds(backoffSeconds);
                outboxEventMapper.scheduleRetry(event.getId(), nextRetryCount, nextRetryAt, errorMsg);
                log.warn("Outbox event delivery failed, scheduled retry #{}/{} in {}s. eventId={}, error={}",
                        nextRetryCount, maxRetries, backoffSeconds, event.getEventId(), errorMsg);
            }
        }
    }
    /**
     * 截短错误信息。
     */
    private String truncateError(String message) {
        if (message == null || message.isBlank()) {
            return "Unknown outbox delivery error";
        }
        return message.length() > 480 ? message.substring(0, 480) : message;
    }
}
