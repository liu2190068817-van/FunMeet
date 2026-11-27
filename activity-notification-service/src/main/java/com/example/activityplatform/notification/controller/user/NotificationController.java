package com.example.activityplatform.notification.controller.user;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.activityplatform.common.Result;
import com.example.activityplatform.common.constant.InternalHeaders;
import com.example.activityplatform.notification.mapper.NotificationMapper;
import com.example.activityplatform.notification.pojo.entity.Notification;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户端站内通知控制器。
 *
 * @folder 用户端/站内通知
 */
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationMapper notificationMapper;

    /**
     * 查询当前登录用户的站内通知列表（按创建时间倒序）。
     */
    @GetMapping
    public Result<List<Notification>> listMyNotifications(
            @RequestHeader(InternalHeaders.USER_ID) Long userId) {
        List<Notification> records = notificationMapper.selectList(
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, userId)
                        .orderByDesc(Notification::getCreatedAt)
                        .orderByDesc(Notification::getId));
        return Result.success(records);
    }

    /**
     * 查询当前登录用户的未读通知数量。
     */
    @GetMapping("/unread-count")
    public Result<Long> countUnread(@RequestHeader(InternalHeaders.USER_ID) Long userId) {
        Long count = notificationMapper.selectCount(
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getUserId, userId)
                        .eq(Notification::getIsRead, false));
        return Result.success(count);
    }

    /**
     * 将当前用户的指定站内通知标记为已读。
     */
    @PatchMapping("/{id}/read")
    public Result<Void> markRead(@RequestHeader(InternalHeaders.USER_ID) Long userId,
                                 @PathVariable("id") Long id) {
        notificationMapper.update(null, new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getId, id)
                .eq(Notification::getUserId, userId)
                .set(Notification::getIsRead, true));
        return Result.success();
    }
}
