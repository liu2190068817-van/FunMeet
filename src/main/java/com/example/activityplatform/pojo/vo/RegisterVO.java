package com.example.activityplatform.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class RegisterVO {
    private Long id;
    private String username;
    private String roleCode;
    private String status;
}