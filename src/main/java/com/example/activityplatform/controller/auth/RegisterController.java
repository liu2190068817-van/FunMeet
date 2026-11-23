package com.example.activityplatform.controller.auth;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.exception.InvalidRegisterRequestException;
import com.example.activityplatform.pojo.dto.RegisterRequestDTO;
import com.example.activityplatform.pojo.vo.RegisterVO;
import com.example.activityplatform.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class RegisterController {
    private final AuthService authService;

    /**
     * 注册一个新的普通用户账号；注册成功后需通过登录接口获取访问令牌。
     *
     * @param request 注册用户名和密码
     * @return 新用户的公开信息
     * @folder 公共接口/认证
     */
    @PostMapping("/register")
    public Result<RegisterVO> register(@Valid @RequestBody RegisterRequestDTO request) {
        if (request == null) {
            throw new InvalidRegisterRequestException();
        }
        return Result.success(authService.register(request));
    }
}
