package com.example.activityplatform.user.controller.auth;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.user.pojo.dto.AuthRequestDTO;
import com.example.activityplatform.user.pojo.vo.LoginVO;
import com.example.activityplatform.user.pojo.vo.UserProfileVO;
import com.example.activityplatform.user.service.UserAccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证控制器（U01 注册、U02 登录）。
 *
 * @folder 认证/账号
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserAccountService userAccountService;

    /**
     * U01 用户注册。
     */
    @PostMapping("/register")
    public Result<UserProfileVO> register(@RequestBody AuthRequestDTO request) {
        return Result.success(userAccountService.register(request));
    }

    /**
     * U02 用户登录。
     */
    @PostMapping("/login")
    public Result<LoginVO> login(@RequestBody AuthRequestDTO request) {
        return Result.success(userAccountService.login(request));
    }
}
