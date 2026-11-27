package com.example.activityplatform.user.controller.user;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.common.constant.InternalHeaders;
import com.example.activityplatform.user.pojo.dto.UpdateUserProfileDTO;
import com.example.activityplatform.user.pojo.vo.UserProfileVO;
import com.example.activityplatform.user.service.UserAccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户端个人资料控制器（U03 / U04）。
 *
 * @folder 用户端/个人资料
 */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserAccountService userAccountService;

    /**
     * U03 查看当前登录用户资料。
     */
    @GetMapping("/me")
    public Result<UserProfileVO> getMyProfile(@RequestHeader(InternalHeaders.USER_ID) Long userId) {
        return Result.success(userAccountService.getProfile(userId));
    }

    /**
     * U04 修改当前登录用户资料。
     */
    @PatchMapping("/me")
    public Result<UserProfileVO> updateMyProfile(@RequestHeader(InternalHeaders.USER_ID) Long userId,
                                                 @RequestBody UpdateUserProfileDTO request) {
        return Result.success(userAccountService.updateProfile(userId, request));
    }
}
