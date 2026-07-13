package com.example.aicustomerservice.controller;

import com.example.aicustomerservice.dto.ApiResponse;
import com.example.aicustomerservice.dto.UserProfileDTO;
import com.example.aicustomerservice.service.JwtAuthenticationFilter;
import com.example.aicustomerservice.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ApiResponse<UserProfileDTO> me(Authentication authentication) {
        JwtAuthenticationFilter.AuthenticatedUser user =
                (JwtAuthenticationFilter.AuthenticatedUser) authentication.getPrincipal();
        return ApiResponse.success(userService.getProfile(user.userId()));
    }
}
