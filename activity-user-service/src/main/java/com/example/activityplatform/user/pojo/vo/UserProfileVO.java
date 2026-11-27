package com.example.activityplatform.user.pojo.vo;

import java.time.Instant;
import lombok.Data;

/**
 * 用户公开资料与管理端摘要视图对象（不含密码与密码哈希）。
 */
@Data
public class UserProfileVO {

    private Long id;
    private String username;
    private String nickname;
    private String avatarUrl;
    private String roleCode;
    private String status;
    private Instant createdAt;
}
