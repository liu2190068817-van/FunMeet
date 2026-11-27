package com.example.activityplatform.controller.user;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.pojo.vo.NotificationVO;
import com.example.activityplatform.pojo.vo.UnreadNotificationCountVO;
import com.example.activityplatform.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户端站内通知接口。
 *
 * @folder 用户端/站内通知
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    /**
     * 查询当前登录用户的站内通知列表（N01）。
     *
     * @param principal 当前登录认证主体
     * @return 站内通知列表
     */
    @GetMapping("/users/me/notifications")
    public Result<List<NotificationVO>> listMyNotifications(
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long userId = Long.valueOf(principal.getName());
        return Result.success(notificationService.listMyNotifications(userId));
    }

    /**
     * 查询当前登录用户的未读站内通知数量（N02）。
     *
     * @param principal 当前登录认证主体
     * @return 未读通知数
     */
    @GetMapping("/users/me/notifications/unread-count")
    public Result<UnreadNotificationCountVO> countMyUnreadNotifications(
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long userId = Long.valueOf(principal.getName());
        return Result.success(notificationService.countMyUnreadNotifications(userId));
    }

    /**
     * 将当前登录用户的指定站内通知标记为已读（N03）。
     *
     * @param id 通知 ID
     * @param principal 当前登录认证主体
     * @return 空结果
     */
    @PatchMapping("/notifications/{id}/read")
    public Result<Void> markAsRead(
            @PathVariable Long id,
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long userId = Long.valueOf(principal.getName());
        notificationService.markNotificationAsRead(userId, id);
        return Result.success();
    }
}
