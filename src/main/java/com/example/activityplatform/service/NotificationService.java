package com.example.activityplatform.service;

import com.example.activityplatform.pojo.vo.NotificationVO;
import com.example.activityplatform.pojo.vo.UnreadNotificationCountVO;

import java.util.List;

/**
 * 站内通知业务接口。
 */
public interface NotificationService {

    /**
     * 查询当前登录用户的全部站内通知，按创建时间倒序排列。
     *
     * @param userId 当前登录用户 ID
     * @return 站内通知列表
     */
    List<NotificationVO> listMyNotifications(Long userId);

    /**
     * 查询当前登录用户的未读站内通知数。
     *
     * @param userId 当前登录用户 ID
     * @return 未读通知计数
     */
    UnreadNotificationCountVO countMyUnreadNotifications(Long userId);

    /**
     * 将当前登录用户的指定站内通知标记为已读（重复标记幂等成功）。
     *
     * @param userId 当前登录用户 ID
     * @param notificationId 通知 ID
     */
    void markNotificationAsRead(Long userId, Long notificationId);
}
