package com.example.aicustomerservice.dto;

import java.time.LocalDateTime;

public record UserProfileDTO(
        Long id,
        String username,
        String nickname,
        LocalDateTime createTime
) {
}
