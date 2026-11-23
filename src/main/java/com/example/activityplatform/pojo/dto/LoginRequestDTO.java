package com.example.activityplatform.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class LoginRequestDTO {
    @NotBlank
    @Size(max = 32)
    private String username;

    @NotBlank
    @Size(max = 72)
    private String password;

    @Override
    public String toString() {
        return "LoginRequestDTO[redacted]";
    }
}