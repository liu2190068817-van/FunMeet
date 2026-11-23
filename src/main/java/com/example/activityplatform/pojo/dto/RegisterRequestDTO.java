package com.example.activityplatform.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequestDTO {
    @NotBlank
    @Size(max = 32)
    private String username;

    @NotBlank
    private String password;

    @Override
    public String toString() {
        return "RegisterRequestDTO[redacted]";
    }
}