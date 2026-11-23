package com.example.activityplatform.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AdminActivityCategoryVO {
    private Long id;
    private String name;
    private String description;
    private Integer sortOrder;
    private String status;
}