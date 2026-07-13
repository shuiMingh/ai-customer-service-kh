package com.example.aicustomerservice.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.aicustomerservice.dto.AuthResponse;
import com.example.aicustomerservice.dto.LoginRequest;
import com.example.aicustomerservice.dto.RegisterRequest;
import com.example.aicustomerservice.dto.UserProfileDTO;
import com.example.aicustomerservice.entity.User;

public interface UserService extends IService<User> {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);

    UserProfileDTO getProfile(Long userId);
}
