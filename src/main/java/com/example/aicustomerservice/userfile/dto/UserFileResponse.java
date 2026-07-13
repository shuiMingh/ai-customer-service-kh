package com.example.aicustomerservice.userfile.dto;

import java.time.LocalDateTime;

public record UserFileResponse(
        Long id,
        Long userId,
        String fileName,
        String fileType,
        String filePath,
        LocalDateTime createTime,
        Integer chunkCount
) {
}
