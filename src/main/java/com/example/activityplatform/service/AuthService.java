package com.example.activityplatform.service;

import com.example.activityplatform.pojo.dto.LoginRequestDTO;
import com.example.activityplatform.pojo.dto.RegisterRequestDTO;
import com.example.activityplatform.pojo.vo.LoginVO;
import com.example.activityplatform.pojo.vo.RegisterVO;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;

public interface AuthService {
    /**
     * 创建普通启用用户，并保存经过 BCrypt 加密后的密码。
     *
     * @param request 注册用户名和密码
     * @return 新建用户的公开信息
     */
    RegisterVO register(RegisterRequestDTO request);

    /**
     * 校验账号密码并为有效账号签发访问令牌。
     *
     * @param request 登录请求信息
     * @return 令牌、有效期及用户角色
     */
    LoginVO login(LoginRequestDTO request);

    /**
     * 校验访问令牌，并读取账号当前状态和角色用于授权。
     *
     * @param token 待校验的访问令牌
     * @return 已认证的用户主体及其权限
     */
    OAuth2AuthenticatedPrincipal authenticate(String token);
}