package com.example.activityplatform.pojo.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;
import lombok.Data;

/**
 * 当前登录用户可修改的个人资料字段。
 */
@Data
public class UpdateUserProfileDTO {
    private String nickname;
    private String avatarUrl;

    @JsonIgnore
    private boolean nicknameProvided;

    @JsonIgnore
    private boolean avatarUrlProvided;

    @JsonSetter("nickname")
    public void setNickname(String nickname) {
        this.nickname = nickname;
        this.nicknameProvided = true;
    }

    @JsonSetter("avatarUrl")
    public void setAvatarUrl(String avatarUrl) {
        this.avatarUrl = avatarUrl;
        this.avatarUrlProvided = true;
    }
}