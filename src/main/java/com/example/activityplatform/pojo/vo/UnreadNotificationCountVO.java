package com.example.activityplatform.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当前用户未读站内通知数量响应对象。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UnreadNotificationCountVO {

    private long unreadCount;
}
