package com.example.activityplatform.service.impl;

import com.example.activityplatform.exception.NotificationNotFoundException;
import com.example.activityplatform.mapper.NotificationMapper;
import com.example.activityplatform.pojo.entity.Notification;
import com.example.activityplatform.pojo.vo.NotificationVO;
import com.example.activityplatform.pojo.vo.UnreadNotificationCountVO;
import com.example.activityplatform.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * 站内通知业务实现类。
 */
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationMapper notificationMapper;

    /**
     * 查询当前登录用户的全部站内通知。
     */
    @Override
    @Transactional(readOnly = true)
    public List<NotificationVO> listMyNotifications(Long userId) {
        return notificationMapper.selectByUserIdOrderByCreatedDesc(userId).stream()
                .map(this::toVO)
                .toList();
    }

    /**
     * 统计当前登录用户的未读站内通知数。
     */
    @Override
    @Transactional(readOnly = true)
    public UnreadNotificationCountVO countMyUnreadNotifications(Long userId) {
        return new UnreadNotificationCountVO(notificationMapper.countUnreadByUserId(userId));
    }

    /**
     * 校验归属权后将指定通知标记为已读；已读记录重复调用按幂等成功处理。
     */
    @Override
    @Transactional
    public void markNotificationAsRead(Long userId, Long notificationId) {
        Notification notification = notificationMapper.selectById(notificationId);
        if (notification == null || !Objects.equals(notification.getUserId(), userId)) {
            throw new NotificationNotFoundException();
        }
        if (notification.getReadAt() != null) {
            return;
        }
        notificationMapper.markAsRead(notificationId, userId);
    }

    private NotificationVO toVO(Notification entity) {
        NotificationVO vo = new NotificationVO();
        vo.setId(entity.getId());
        vo.setType(entity.getType());
        vo.setTitle(entity.getTitle());
        vo.setContent(entity.getContent());
        vo.setRelatedActivityId(entity.getRelatedActivityId());
        vo.setRead(entity.getReadAt() != null);
        vo.setReadAt(entity.getReadAt());
        vo.setCreatedAt(entity.getCreatedAt());
        return vo;
    }
}
