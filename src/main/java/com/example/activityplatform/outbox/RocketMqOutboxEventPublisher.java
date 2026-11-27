package com.example.activityplatform.outbox;

import com.example.activityplatform.pojo.entity.OutboxEvent;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.common.message.Message;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 基于 RocketMQ 的发件箱事件发布器。
 * 当 app.outbox.transport=rocketmq 时自动替换进程内实现，将 Outbox 事件可靠投递至 RocketMQ Topic。
 */
@Slf4j
@Component
// 只有配置为 rocketmq 时，Spring 才会创建这个 Bean 并替换掉进程内实现 InProcessOutboxEventPublisher
@ConditionalOnProperty(name = "app.outbox.transport", havingValue = "rocketmq")
@RequiredArgsConstructor
public class RocketMqOutboxEventPublisher implements OutboxEventPublisher {

    private final ObjectMapper objectMapper;

    @Value("${app.rocketmq.name-server}")
    private String nameServer;

    @Value("${app.rocketmq.producer-group}")
    private String producerGroup;

    @Value("${app.rocketmq.topic}")
    private String topic;

    private DefaultMQProducer producer;
    /**
     * 初始化并启动 RocketMQ Producer。
     */
    @PostConstruct
    public void start() {
        DefaultMQProducer mqProducer = new DefaultMQProducer(producerGroup);
        mqProducer.setNamesrvAddr(nameServer);
        mqProducer.setSendMsgTimeout(3000);
        mqProducer.setRetryTimesWhenSendFailed(2);
        try {
            mqProducer.start();
            this.producer = mqProducer;
            log.info("RocketMQ Outbox Producer started. namesrv={}, group={}, topic={}",
                    nameServer, producerGroup, topic);
        } catch (Exception ex) {
            log.warn("RocketMQ Outbox Producer start failed (will retry on publish): {}", ex.getMessage());
        }
    }

    /**
     * 关闭 RocketMQ Producer。
     */
    @PreDestroy
    public void shutdown() {
        if (producer != null) {
            producer.shutdown();
        }
    }

    /**
     * 核心方法
     * 将 Outbox 事件同步发送到 RocketMQ，以 eventType 作为 Tag、eventId 作为 Keys 便于追踪与排查。
     */
    @Override
    public void publish(OutboxEvent event) {
        if (producer == null) {
            throw new IllegalStateException("RocketMQ producer is not started");
        }
        try {
            String envelopeJson = objectMapper.writeValueAsString(Map.of(
                    "eventId", event.getEventId(),
                    "eventType", event.getEventType(),
                    "payload", event.getPayload()
            ));
            Message message = new Message(
                    topic, // 发往哪个主题（funmeet-notification-topic）
                    event.getEventType(), // Tag 用于消费端按 Tag 过滤
                    event.getEventId(), // Key 排障时可以按 eventId 秒查消息轨迹
                    envelopeJson.getBytes(StandardCharsets.UTF_8) // 实际传输的消息
            );
            // 交给 broker 发送
            SendResult result = producer.send(message);
            // 检查发送结果
            if (result.getSendStatus() != SendStatus.SEND_OK) {
                throw new IllegalStateException("RocketMQ send not OK: " + result.getSendStatus());
            }
            // 打印发送日志
            log.info("RocketMQ published eventId={}, type={}, msgId={}",
                    event.getEventId(), event.getEventType(), result.getMsgId());
        } catch (Exception ex) {
            // 抛出异常表示发送失败
            throw new IllegalStateException("Failed to publish event to RocketMQ: " + ex.getMessage(), ex);
        }
    }
}
