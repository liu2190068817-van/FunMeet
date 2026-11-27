package com.example.activityplatform.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.activityplatform.enumeration.UserStatus;
import com.example.activityplatform.user.mapper.UserMapper;
import com.example.activityplatform.user.pojo.dto.AuthRequestDTO;
import com.example.activityplatform.user.pojo.dto.UpdateUserProfileDTO;
import com.example.activityplatform.user.pojo.dto.UpdateUserStatusDTO;
import com.example.activityplatform.user.pojo.entity.User;
import com.example.activityplatform.user.pojo.vo.LoginVO;
import com.example.activityplatform.user.pojo.vo.UserProfileVO;
import com.example.activityplatform.user.service.UserAccountService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * 用户与认证核心业务实现类。
 */
@Service
@RequiredArgsConstructor
public class UserAccountServiceImpl implements UserAccountService {

    private static final long TOKEN_TTL_SECONDS = 3600L;
    private static final int MAX_USERNAME_LENGTH = 32;
    private static final int MAX_BCRYPT_BYTES = 72;
    private static final String USER_STATUS_KEY_PREFIX = "user:status:";

    private final UserMapper userMapper;
    private final StringRedisTemplate redisTemplate;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Value("${app.jwt.secret:}")
    private String jwtSecret;

    /**
     * U01 创建普通启用用户，密码使用 BCrypt 哈希存储。
     */
    @Override
    public UserProfileVO register(AuthRequestDTO request) {
        if (request == null || request.getUsername() == null || request.getPassword() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_REGISTER_REQUEST");
        }
        String username = request.getUsername().trim();
        String password = request.getPassword();
        if (username.isEmpty() || username.length() > MAX_USERNAME_LENGTH || password.isBlank()
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_REGISTER_REQUEST");
        }

        User existing = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (existing != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "USERNAME_ALREADY_EXISTS");
        }

        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setNickname(username);
        user.setRoleCode("USER");
        user.setStatus(UserStatus.ACTIVE.name());
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "USERNAME_ALREADY_EXISTS");
        }
        return toVO(user);
    }

    /**
     * U02 校验用户名、密码与账号状态并签发 HS256 JWT。
     */
    @Override
    public LoginVO login(AuthRequestDTO request) {
        if (request == null || request.getUsername() == null || request.getPassword() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS");
        }
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, request.getUsername().trim()));
        if (user == null || !UserStatus.ACTIVE.name().equals(user.getStatus())
                || request.getPassword().getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_BYTES
                || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS");
        }

        long now = System.currentTimeMillis();
        String token = Jwts.builder()
                .claims(Map.of("sub", user.getId().toString(), "role", user.getRoleCode()))
                .issuedAt(new Date(now))
                .expiration(new Date(now + TOKEN_TTL_SECONDS * 1000L))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret)))
                .compact();

        LoginVO vo = new LoginVO();
        vo.setAccessToken(token);
        vo.setTokenType("Bearer");
        vo.setExpiresIn(TOKEN_TTL_SECONDS);
        vo.setRoleCode(user.getRoleCode());
        return vo;
    }

    /**
     * U03 查询当前登录用户资料（不返回密码哈希）。
     */
    @Override
    public UserProfileVO getProfile(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND");
        }
        return toVO(user);
    }

    /**
     * U04 局部更新昵称或头像地址。
     */
    @Override
    public UserProfileVO updateProfile(Long userId, UpdateUserProfileDTO request) {
        if (request == null || (request.getNickname() == null && request.getAvatarUrl() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_USER_PROFILE");
        }
        LambdaUpdateWrapper<User> wrapper = new LambdaUpdateWrapper<User>().eq(User::getId, userId);
        if (request.getNickname() != null) {
            String nickname = request.getNickname().trim();
            if (nickname.isEmpty() || nickname.length() > MAX_USERNAME_LENGTH) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_USER_PROFILE");
            }
            wrapper.set(User::getNickname, nickname);
        }
        if (request.getAvatarUrl() != null) {
            String avatar = request.getAvatarUrl().trim();
            if (avatar.length() > 512) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_USER_PROFILE");
            }
            wrapper.set(User::getAvatarUrl, avatar.isEmpty() ? null : avatar);
        }
        int updated = userMapper.update(null, wrapper);
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND");
        }
        return getProfile(userId);
    }

    /**
     * A08 管理员按创建时间倒序查询全部用户。
     */
    @Override
    public List<UserProfileVO> listAllUsers() {
        List<User> users = userMapper.selectList(
                new LambdaQueryWrapper<User>()
                        .orderByDesc(User::getCreatedAt)
                        .orderByDesc(User::getId));
        return users.stream().map(this::toVO).collect(Collectors.toList());
    }

    /**
     * A09 管理员停用或恢复账号，并立即同步 Redis 供网关实时拦截。
     */
    @Override
    public UserProfileVO updateUserStatus(Long targetUserId, UpdateUserStatusDTO request) {
        if (request == null || request.getStatus() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_USER_STATUS");
        }
        User user = userMapper.selectById(targetUserId);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND");
        }
        String targetStatus = request.getStatus().name();
        if (!targetStatus.equals(user.getStatus())) {
            userMapper.update(null, new LambdaUpdateWrapper<User>()
                    .eq(User::getId, targetUserId)
                    .set(User::getStatus, targetStatus));
            user.setStatus(targetStatus);
        }
        redisTemplate.opsForValue().set(
                USER_STATUS_KEY_PREFIX + targetUserId, targetStatus, Duration.ofHours(24));
        return toVO(user);
    }

    private UserProfileVO toVO(User user) {
        UserProfileVO vo = new UserProfileVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setAvatarUrl(user.getAvatarUrl());
        vo.setRoleCode(user.getRoleCode());
        vo.setStatus(user.getStatus());
        vo.setCreatedAt(user.getCreatedAt());
        return vo;
    }
}
