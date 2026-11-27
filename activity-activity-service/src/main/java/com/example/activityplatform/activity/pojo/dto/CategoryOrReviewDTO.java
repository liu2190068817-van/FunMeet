package com.example.activityplatform.activity.pojo.dto;

import lombok.Data;

/**
 * A03 审核拒绝请求参数与分类名称/状态请求参数。
 */
@Data
public class CategoryOrReviewDTO {

    private String name;
    private Boolean enabled;
    private String reason;
}
