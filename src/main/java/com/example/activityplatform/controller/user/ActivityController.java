package com.example.activityplatform.controller.user;

import com.example.activityplatform.common.PageResult;
import com.example.activityplatform.common.Result;
import com.example.activityplatform.pojo.dto.ActivityQueryDTO;
import com.example.activityplatform.pojo.dto.CreateActivityDTO;
import com.example.activityplatform.pojo.dto.UpdateActivityDTO;
import com.example.activityplatform.pojo.vo.ActivitySubmittedVO;
import com.example.activityplatform.pojo.vo.ActivityRegistrationVO;
import com.example.activityplatform.pojo.vo.ActivityUpdatedVO;
import com.example.activityplatform.pojo.vo.PublicActivityDetailVO;
import com.example.activityplatform.pojo.vo.PublicActivityListVO;
import com.example.activityplatform.service.ActivityService;
import com.example.activityplatform.service.ActivityRegistrationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/activities")
public class ActivityController {
    private final ActivityService activityService;
    private final ActivityRegistrationService activityRegistrationService;

    /**
     * 创建活动并提交审核；发起人 ID 从当前认证主体读取。
     *
     * @param request 活动创建字段
     * @param principal 当前认证用户
     * @return 新活动的提交结果
     * @folder 用户端
     */
    @PostMapping
    public Result<ActivitySubmittedVO> createActivity(@Valid @RequestBody CreateActivityDTO request,
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long organizerId = Long.valueOf(principal.getName());
        return Result.success(activityService.createActivity(organizerId, request));
    }

    /**
     * 修改当前登录用户自己发起的活动；请求中未提供的字段保持不变。
     *
     * @param id 活动 ID
     * @param request 活动修改字段
     * @param principal 当前认证用户
     * @return 修改后的活动信息
     * @folder 用户端
     */
    @PatchMapping("/{id}")
    public Result<ActivityUpdatedVO> updateActivity(@PathVariable Long id,
            @Valid @RequestBody UpdateActivityDTO request,
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long organizerId = Long.valueOf(principal.getName());
        return Result.success(activityService.updateOrganizedActivity(organizerId, id, request));
    }

    /**
     * 将当前登录用户自己的已拒绝活动重新提交审核。
     *
     * @param id 活动 ID
     * @param principal 当前认证用户
     * @return 待审核状态的活动信息
     * @folder 用户端
     */
    @PostMapping("/{id}/resubmit")
    public Result<ActivitySubmittedVO> resubmitActivity(@PathVariable Long id,
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long organizerId = Long.valueOf(principal.getName());
        return Result.success(activityService.resubmitRejectedActivity(organizerId, id));
    }

    /**
     * 取消当前登录用户自己待审核或已发布的活动。
     *
     * @param id 活动 ID
     * @param principal 当前认证用户
     * @return 取消操作结果
     * @folder 用户端
     */
    @PostMapping("/{id}/cancel")
    public Result<Void> cancelOrganizedActivity(@PathVariable Long id,
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long organizerId = Long.valueOf(principal.getName());
        activityService.cancelOrganizedActivity(organizerId, id);
        return Result.success();
    }

    /**
     * 将当前登录用户自己的已发布且已开始活动标记为完成。
     *
     * @param id 活动 ID
     * @param principal 当前认证用户
     * @return 完成操作结果
     * @folder 用户端
     */
    @PostMapping("/{id}/complete")
    public Result<Void> completeOrganizedActivity(@PathVariable Long id,
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long organizerId = Long.valueOf(principal.getName());
        activityService.completeOrganizedActivity(organizerId, id);
        return Result.success();
    }

    /**
     * 分页浏览公开活动，支持按标题、分类和开始时间筛选。
     * @folder 用户端
     */
    @GetMapping
    public Result<PageResult<PublicActivityListVO>> listActivities(@Valid @ModelAttribute ActivityQueryDTO query) {
        return Result.success(activityService.listPublicActivities(query));
    }

    /**
     * 为当前登录用户报名活动；参与者身份从 Token 获取，且不允许发起人报名自己的活动。
     *
     * @param id 活动 ID
     * @param principal 当前认证用户
     * @return 报名成功信息
     * @folder 用户端
     */
    @PostMapping("/{id}/registrations")
    public Result<ActivityRegistrationVO> registerForActivity(@PathVariable Long id,
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long userId = Long.valueOf(principal.getName());
        return Result.success(activityRegistrationService.registerActivity(id, userId));
    }

    /**
     * 取消当前登录用户自己的活动报名；活动开始前可退出，截止报名后仍可取消。
     *
     * @param id 活动 ID
     * @param principal 当前认证用户
     * @return 取消操作结果
     * @folder 用户端
     */
    @DeleteMapping("/{id}/registrations/me")
    public Result<Void> cancelMyRegistration(@PathVariable Long id,
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long userId = Long.valueOf(principal.getName());
        activityRegistrationService.cancelRegistration(id, userId);
        return Result.success();
    }

    /**
     * 查询已发布活动的完整介绍、时间地点、人数及当前报名状态。
     * @folder 用户端
     */
    @GetMapping("/{id}")
    public Result<PublicActivityDetailVO> getActivityDetail(@PathVariable Long id) {
        return Result.success(activityService.getPublicActivityDetail(id));
    }
}