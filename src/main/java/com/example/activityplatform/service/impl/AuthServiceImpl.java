package com.example.activityplatform.service.impl;

import com.example.activityplatform.common.utils.JwtUtil;
import com.example.activityplatform.exception.InvalidRegisterRequestException;
import com.example.activityplatform.exception.UsernameAlreadyExistsException;
import com.example.activityplatform.mapper.UserMapper;
import com.example.activityplatform.pojo.dto.LoginRequestDTO;
import com.example.activityplatform.pojo.dto.RegisterRequestDTO;
import com.example.activityplatform.pojo.entity.User;
import com.example.activityplatform.pojo.vo.LoginVO;
import com.example.activityplatform.pojo.vo.RegisterVO;
import com.example.activityplatform.service.AuthService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DefaultOAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthServiceImpl implements AuthService {
    private static final long TOKEN_TTL_SECONDS = 3600;
    private static final int MAX_USERNAME_LENGTH = 32;
    private static final int MAX_BCRYPT_PASSWORD_BYTES = 72;

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final String jwtSecret;
    private final String dummyPasswordHash;

    public AuthServiceImpl(UserMapper userMapper,
                           PasswordEncoder passwordEncoder,
                           @Value("${app.jwt.secret:}") String jwtSecret) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        if (jwtSecret == null || jwtSecret.isBlank()) {
            throw new IllegalStateException("Configure app.jwt.secret before starting the application");
        }
        try {
            if (Base64.getDecoder().decode(jwtSecret).length < 32) {
                throw new IllegalArgumentException("JWT key is too short");
            }
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("app.jwt.secret must be Base64-encoded and at least 256 bits", exception);
        }
        this.jwtSecret = jwtSecret;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * 创建普通启用用户；用户名去除首尾空格，密码以 BCrypt 哈希形式保存。
     *
     * @param request 注册用户名和密码
     * @return 新建用户的公开信息，不包含密码或访问令牌
     */
    @Override
    public RegisterVO register(RegisterRequestDTO request) {
        if (request == null || request.getUsername() == null || request.getPassword() == null) {
            throw new InvalidRegisterRequestException();
        }

        String username = request.getUsername().trim();
        String password = request.getPassword();
        if (username.isEmpty() || username.length() > MAX_USERNAME_LENGTH || password.isBlank()
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_PASSWORD_BYTES) {
            throw new InvalidRegisterRequestException();
        }

        if (userMapper.selectByUsername(username) != null) {
            throw new UsernameAlreadyExistsException();
        }

        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setNickname(username);
        user.setRoleCode("USER");
        user.setStatus("ACTIVE");
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException exception) {
            // 唯一索引负责处理并发注册下的重名竞争。
            throw new UsernameAlreadyExistsException();
        }

        return new RegisterVO(user.getId(), user.getUsername(), user.getRoleCode(), user.getStatus());
    }

    /**
     * 校验账号状态和密码；校验通过后签发包含用户 ID 与角色的 JWT。
     *
     * @param request 登录请求信息
     * @return 令牌、有效期及用户角色
     */
    @Override
    public LoginVO login(LoginRequestDTO request) {
        User user = userMapper.selectByUsername(request.getUsername());
        String hash = user == null ? dummyPasswordHash : user.getPasswordHash();
        boolean passwordMatches = request.getPassword().getBytes(StandardCharsets.UTF_8).length <= MAX_BCRYPT_PASSWORD_BYTES
                && passwordEncoder.matches(request.getPassword(), hash);
        if (user == null || !passwordMatches || !"ACTIVE".equals(user.getStatus())) {
            throw new BadCredentialsException("Invalid username or password");
        }

        String token = JwtUtil.createJWT(jwtSecret, TOKEN_TTL_SECONDS * 1000,
                Map.of("sub", user.getId().toString(), "role", user.getRoleCode()));
        return new LoginVO(token, "Bearer", TOKEN_TTL_SECONDS, user.getRoleCode());
    }

    /**
     * 校验 JWT 并从数据库读取账号当前状态和角色，构造已认证用户主体。
     *
     * @param token 待校验的访问令牌
     * @return 已认证的用户主体及其权限
     */
    @Override
    public OAuth2AuthenticatedPrincipal authenticate(String token) {
        long userId;
        try {
            Claims claims = JwtUtil.parseJWT(jwtSecret, token);
            if (claims.getExpiration() == null || claims.get("role", String.class) == null) {
                throw new IllegalArgumentException("Required claim missing");
            }
            userId = Long.parseLong(claims.getSubject());
        } catch (JwtException | IllegalArgumentException exception) {
            throw new BadOpaqueTokenException("Invalid access token");
        }

        User user = userMapper.selectById(userId);
        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            throw new BadOpaqueTokenException("Account is unavailable");
        }
        return new DefaultOAuth2AuthenticatedPrincipal(
                // 用户 ID
                Long.toString(userId),
                Map.<String, Object>of("sub", Long.toString(userId)),
                // 用户角色
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRoleCode())));
    }
}