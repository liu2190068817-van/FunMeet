package com.example.activityplatform.controller.user;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.pojo.vo.ActivityRegistrationListVO;
import com.example.activityplatform.service.ActivityRegistrationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/organizer/activities")
@RequiredArgsConstructor
public class OrganizerActivityController {

    private final ActivityRegistrationService activityRegistrationService;

    /**
     * 查询活动当前有效报名者名单；发起人仅能查看自己的活动，管理员可以查看任意活动。
     *
     * @param id 活动 ID
     * @param principal 当前已认证用户
     * @return 活动有效报名者列表
     * @folder 用户端
     */
    @GetMapping("/{id}/registrations")
    public Result<List<ActivityRegistrationListVO>> listActivityRegistrations(
            @PathVariable Long id,
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long requesterId = Long.valueOf(principal.getName());
        boolean administrator = principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ADMIN"::equals);
        return Result.success(activityRegistrationService.listActivityRegistrations(
                id, requesterId, administrator));
    }
}