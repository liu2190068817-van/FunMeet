package com.example.activityplatform.controller.user;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.pojo.dto.UpdateUserProfileDTO;
import com.example.activityplatform.pojo.vo.OrganizedActivityListVO;
import com.example.activityplatform.pojo.vo.MyActivityRegistrationVO;
import com.example.activityplatform.pojo.vo.UserProfileVO;
import com.example.activityplatform.service.ActivityService;
import com.example.activityplatform.service.ActivityRegistrationService;
import com.example.activityplatform.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final ActivityService activityService;
    private final ActivityRegistrationService activityRegistrationService;

    /**
     * 查询当前登录用户自己的资料，用户 ID 由认证主体提供而非由请求参数指定。
     *
     * @param principal 当前已认证用户
     * @return 当前用户的公开资料
     * @folder 用户端
     */
    @GetMapping("/me")
    public Result<UserProfileVO> getMyProfile(
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long userId = Long.valueOf(principal.getName());
        return Result.success(userService.getMyProfile(userId));
    }

    /**
     * 查询当前登录用户自己发起的活动，包含全部状态及可能的审核拒绝原因。
     *
     * @param principal 当前已认证用户
     * @return 当前用户发起的活动列表
     * @folder 用户端
     */
    @GetMapping("/me/organized-activities")
    public Result<List<OrganizedActivityListVO>> listMyOrganizedActivities(
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long userId = Long.valueOf(principal.getName());
        return Result.success(activityService.listOrganizedActivities(userId));
    }

    /**
     * 查询当前登录用户的全部报名历史，包含已取消报名及已取消活动。
     *
     * @param principal 当前已认证用户
     * @return 当前用户的报名历史列表
     * @folder 用户端
     */
    @GetMapping("/me/registrations")
    public Result<List<MyActivityRegistrationVO>> listMyRegistrations(
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long userId = Long.valueOf(principal.getName());
        return Result.success(activityRegistrationService.listMyRegistrations(userId));
    }

    /**
     * 修改当前登录用户的昵称或头像，只处理请求中明确提供的字段。
     *
     * @param request 要修改的个人资料字段
     * @param principal 当前已认证用户
     * @return 修改后的个人资料
     * @folder 用户端
     */
    @PatchMapping("/me")
    public Result<UserProfileVO> updateMyProfile(
            @RequestBody UpdateUserProfileDTO request,
            @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal) {
        Long userId = Long.valueOf(principal.getName());
        return Result.success(userService.updateMyProfile(userId, request));
    }
}