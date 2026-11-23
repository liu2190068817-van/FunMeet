package com.example.activityplatform.pojo.dto;

import com.example.activityplatform.enumeration.UserStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateUserStatusDTO {
    @NotNull
    private UserStatus status;
}