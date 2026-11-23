package com.example.activityplatform.controller.auth;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.pojo.dto.LoginRequestDTO;
import com.example.activityplatform.service.AuthService;
import com.example.activityplatform.pojo.vo.LoginVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;

    /**
     * 校验用户登录信息，成功后返回访问令牌。
     *
     * @param request 登录请求信息
     * @return 登录结果和访问令牌
     * @folder 公共接口/认证
     */
    @PostMapping("/login")
    public ResponseEntity<Result<LoginVO>> login(@Valid @RequestBody LoginRequestDTO request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(Result.success(authService.login(request)));
    }
}
