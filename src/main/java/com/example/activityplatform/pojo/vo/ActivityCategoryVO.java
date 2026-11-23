package com.example.activityplatform.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ActivityCategoryVO {
    private Long id;
    private String name;
    private String description;
    private Integer sortOrder;
}