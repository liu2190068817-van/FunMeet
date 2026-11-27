package com.example.activityplatform.activity.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;
import lombok.Data;

/**
 * 活动分类实体，对应 funmeet_activity.activity_categories 表。
 */
@Data
@TableName("activity_categories")
public class ActivityCategory {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private Boolean enabled;
    private Instant createdAt;
    private Instant updatedAt;
}
