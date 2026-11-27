package com.example.activityplatform.outbox;

import com.example.activityplatform.pojo.entity.OutboxEvent;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

/**
 * RocketMQ 站内通知消费者监听器。
 * 订阅通知 Topic，反序列化后交由 NotificationEventConsumer 执行幂等落库；
 * 消费异常时返回 RECONSUME_LATER 触发 RocketMQ 重试与死信队列机制。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.outbox.transport", havingValue = "rocketmq")
@RequiredArgsConstructor
public class RocketMqNotificationListener {

    private final NotificationEventConsumer notificationEventConsumer;
    private final ObjectMapper objectMapper;

    @Value("${app.rocketmq.name-server}")
    private String nameServer;

    @Value("${app.rocketmq.consumer-group}")
    private String consumerGroup;

    @Value("${app.rocketmq.topic}")
    private String topic;

    private DefaultMQPushConsumer consumer;

    @PostConstruct
    public void start() {
        DefaultMQPushConsumer pushConsumer = new DefaultMQPushConsumer(consumerGroup);
        pushConsumer.setNamesrvAddr(nameServer);
        pushConsumer.setMaxReconsumeTimes(5);
        try {
            pushConsumer.subscribe(topic, "*");
            pushConsumer.registerMessageListener((MessageListenerConcurrently) (messages, context) -> {
                for (MessageExt msg : messages) {
                    try {
                        String body = new String(msg.getBody(), StandardCharsets.UTF_8);
                        JsonNode envelope = objectMapper.readTree(body);
                        OutboxEvent event = new OutboxEvent();
                        event.setEventId(envelope.get("eventId").asText());
                        event.setEventType(envelope.get("eventType").asText());
                        event.setPayload(envelope.get("payload").asText());
                        notificationEventConsumer.consume(event);
                    } catch (Exception ex) {
                        log.error("RocketMQ consume failed, will retry later. msgId={}, reconsumeTimes={}, error={}",
                                msg.getMsgId(), msg.getReconsumeTimes(), ex.getMessage());
                        return ConsumeConcurrentlyStatus.RECONSUME_LATER;
                    }
                }
                return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
            });
            pushConsumer.start();
            this.consumer = pushConsumer;
            log.info("RocketMQ Notification Consumer started. namesrv={}, group={}, topic={}",
                    nameServer, consumerGroup, topic);
        } catch (Exception ex) {
            log.warn("RocketMQ Notification Consumer start failed: {}", ex.getMessage());
        }
    }

    @PreDestroy
    public void shutdown() {
        if (consumer != null) {
            consumer.shutdown();
        }
    }
}
