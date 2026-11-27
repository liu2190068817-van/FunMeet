package com.example.activityplatform.outbox;

import com.example.activityplatform.pojo.entity.OutboxEvent;

/**
 * 发件箱事件发布器抽象接口。
 * 阶段 4 方案 A 默认使用进程内异步/直投实现；后续接入 RabbitMQ/RocketMQ 时仅需替换此实现，业务代码零改动。
 */
public interface OutboxEventPublisher {

    /**
     * 发布一条发件箱事件到下游消费者或消息中间件。
     *
     * @param event 待发布的发件箱事件
     */
    void publish(OutboxEvent event);
}
