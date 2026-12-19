package com.best4u.backend.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class VerifyCodeRequest {
    @NotBlank private String challengeId;
    @NotBlank @Pattern(regexp = "\\d{6}", message = "Enter the 6-digit code.") private String code;
}
