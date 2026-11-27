package com.example.activityplatform.api.dto;

import lombok.Data;

/**
 * 内部服务间传递的用户基础资料摘要。
 */
@Data
public class UserSummaryDTO {

    private Long id;
    private String nickname;
    private String avatarUrl;
}
