package com.example.activityplatform.user.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;
import lombok.Data;

/**
 * 用户实体，对应 funmeet_user.`User` 表。
 */
@Data
@TableName("`User`")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String passwordHash;
    private String nickname;
    private String avatarUrl;
    private String roleCode;
    private String status;
    private Instant createdAt;
    private Instant updatedAt;
}
