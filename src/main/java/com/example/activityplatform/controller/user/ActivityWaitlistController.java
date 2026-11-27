package com.example.activityplatform.controller.user;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.pojo.vo.WaitlistVO;
import com.example.activityplatform.service.ActivityWaitlistService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户端活动候补排队接口。
 *
 * @folder 用户端/活动候补
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ActivityWaitlistController {

    private final ActivityWaitlistService waitlistService;

    /**
     * 满员活动加入候补队列（W01）。
     */
    @PostMapping("/activities/{id}/waitlist")
    public Result<WaitlistVO> joinWaitlist(@PathVariable Long id,
                                           @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long userId = Long.valueOf(principal.getName());
        return Result.success(waitlistService.joinWaitlist(id, userId));
    }

    /**
     * 退出指定活动的候补队列（W02）。
     */
    @DeleteMapping("/activities/{id}/waitlist/me")
    public Result<Void> cancelWaitlist(@PathVariable Long id,
                                       @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long userId = Long.valueOf(principal.getName());
        waitlistService.cancelWaitlist(id, userId);
        return Result.success();
    }

    /**
     * 查询当前登录用户的候补记录与排队位次（W03）。
     */
    @GetMapping("/users/me/waitlist")
    public Result<List<WaitlistVO>> listMyWaitlist(
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long userId = Long.valueOf(principal.getName());
        return Result.success(waitlistService.listMyWaitlist(userId));
    }
}
