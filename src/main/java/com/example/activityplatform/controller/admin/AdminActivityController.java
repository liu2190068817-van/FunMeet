package com.example.activityplatform.controller.admin;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.pojo.dto.RejectActivityDTO;
import com.example.activityplatform.enumeration.ActivityStatus;
import com.example.activityplatform.pojo.vo.AdminActivityListVO;
import com.example.activityplatform.service.ActivityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/activities")
@RequiredArgsConstructor
public class AdminActivityController {

    private final ActivityService activityService;

    /**
     * 查询管理端活动列表；可选状态筛选，管理员可查看所有审核状态的活动。
     *
     * @param status 可选活动状态
     * @return 活动列表
     * @folder 管理端
     */
    @GetMapping
    public Result<List<AdminActivityListVO>> listActivities(
            @RequestParam(required = false) ActivityStatus status) {
        return Result.success(activityService.listAdminActivities(status));
    }

    /**
     * 审核通过待审核活动，并记录当前管理员及审核时间。
     *
     * @param id 活动 ID
     * @param principal 当前已认证的管理员
     * @return 审核操作结果
     * @folder 管理端
     */
    @PostMapping("/{id}/approve")
    public Result<Void> approveActivity(
            @PathVariable Long id,
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        activityService.approveActivity(id, Long.valueOf(principal.getName()));
        return Result.success();
    }

    /**
     * 拒绝待审核活动，保存必填原因并记录当前管理员及审核时间。
     *
     * @param id 活动 ID
     * @param request 拒绝原因
     * @param principal 当前已认证的管理员
     * @return 审核操作结果
     * @folder 管理端
     */
    @PostMapping("/{id}/reject")
    public Result<Void> rejectActivity(
            @PathVariable Long id,
            @Valid @RequestBody RejectActivityDTO request,
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        String reason = request == null ? null : request.getReason();
        activityService.rejectActivity(id, Long.valueOf(principal.getName()), reason);
        return Result.success();
    }

    /**
     * 取消违规的已发布活动；该管理操作不要求管理员是活动发起人。
     *
     * @param id 活动 ID
     * @return 取消操作结果
     * @folder 管理端
     */
    @PostMapping("/{id}/cancel")
    public Result<Void> cancelActivity(@PathVariable Long id) {
        activityService.cancelActivity(id);
        return Result.success();
    }
}
