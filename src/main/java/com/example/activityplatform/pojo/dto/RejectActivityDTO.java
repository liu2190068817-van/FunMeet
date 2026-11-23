package com.example.activityplatform.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RejectActivityDTO {

    @NotBlank
    @Size(max = 500)
    private String reason;
}
