package com.example.activityplatform.notification.mq;

import com.example.activityplatform.api.event.NotificationEventDTO;
import com.example.activityplatform.notification.service.NotificationEventService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * 消息服务 RocketMQ 消费者，接收跨服务异步事件并幂等写入站内通知。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationRocketMqConsumer {

    private final NotificationEventService notificationEventService;
    private final ObjectMapper objectMapper;

    @Value("${app.rocketmq.consumer-enabled:false}")
    private boolean consumerEnabled;

    @Value("${app.rocketmq.name-server:localhost:9876}")
    private String nameServer;

    @Value("${app.rocketmq.consumer-group:funmeet-notification-consumer-group}")
    private String consumerGroup;

    @Value("${app.rocketmq.topic:activity-notification-topic}")
    private String topic;

    private DefaultMQPushConsumer consumer;

    /**
     * 应用启动时按开关初始化 RocketMQ Push 消费者。
     */
    @PostConstruct
    public void start() throws Exception {
        if (!consumerEnabled) {
            return;
        }
        consumer = new DefaultMQPushConsumer(consumerGroup);
        consumer.setNamesrvAddr(nameServer);
        consumer.subscribe(topic, "*");
        consumer.registerMessageListener((MessageListenerConcurrently) (messages, context) -> {
            for (MessageExt msg : messages) {
                try {
                    String json = new String(msg.getBody(), StandardCharsets.UTF_8);
                    NotificationEventDTO event = objectMapper.readValue(json, NotificationEventDTO.class);
                    notificationEventService.saveIdempotent(event);
                } catch (Exception ex) {
                    log.error("Failed to consume notification message {}", msg.getMsgId(), ex);
                    return ConsumeConcurrentlyStatus.RECONSUME_LATER;
                }
            }
            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
        });
        consumer.start();
    }

    /**
     * 应用优雅停机时关闭 RocketMQ 消费者。
     */
    @PreDestroy
    public void shutdown() {
        if (consumer != null) {
            consumer.shutdown();
        }
    }
}
