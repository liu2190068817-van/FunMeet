package com.example.activityplatform.outbox;

import com.example.activityplatform.pojo.entity.OutboxEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 进程内发件箱发布器：当 app.outbox.transport=in-process 时生效，直接投递给本地幂等消费者。
 */
@Component
@ConditionalOnProperty(name = "app.outbox.transport", havingValue = "in-process", matchIfMissing = true)
@RequiredArgsConstructor
public class InProcessOutboxEventPublisher implements OutboxEventPublisher {

    private final NotificationEventConsumer notificationEventConsumer;

    @Override
    public void publish(OutboxEvent event) {
        notificationEventConsumer.consume(event);
    }
}
