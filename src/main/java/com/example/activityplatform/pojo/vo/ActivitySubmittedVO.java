package com.example.activityplatform.pojo.vo;

import com.example.activityplatform.enumeration.ActivityStatus;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 活动提交审核后的简要结果。
 */
@Data
@AllArgsConstructor
public class ActivitySubmittedVO {
    private Long id;
    private String title;
    private ActivityStatus status;
}