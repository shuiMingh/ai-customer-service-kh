package com.example.aicustomerservice.userfile.controller;

import com.example.aicustomerservice.dto.ApiResponse;
import com.example.aicustomerservice.service.JwtAuthenticationFilter;
import com.example.aicustomerservice.userfile.dto.UserFileResponse;
import com.example.aicustomerservice.userfile.service.UserFileService;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/user-files")
public class UserFileController {

    private final UserFileService userFileService;

    public UserFileController(UserFileService userFileService) {
        this.userFileService = userFileService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<UserFileResponse> upload(
            @RequestPart("file") MultipartFile file,
            Authentication authentication
    ) {
        return ApiResponse.success(userFileService.uploadPrivateKnowledge(extractUserId(authentication), file));
    }

    @GetMapping
    public ApiResponse<List<UserFileResponse>> list(Authentication authentication) {
        return ApiResponse.success(userFileService.listUserFiles(extractUserId(authentication)));
    }

    private Long extractUserId(Authentication authentication) {
        if (authentication == null || authentication.getPrincipal() == null) {
            throw new IllegalArgumentException("Login is required");
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof JwtAuthenticationFilter.AuthenticatedUser authenticatedUser) {
            return authenticatedUser.userId();
        }
        throw new IllegalArgumentException("Login is required");
    }
}
