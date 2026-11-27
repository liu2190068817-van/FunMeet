package com.example.activityplatform.notification.service;

import com.example.activityplatform.api.event.NotificationEventDTO;

/**
 * 站内通知事件幂等落库服务接口。
 */
public interface NotificationEventService {

    /**
     * 幂等保存一条通知事件；若 dedupKey 已存在则忽略并返回 false。
     */
    boolean saveIdempotent(NotificationEventDTO event);
}
