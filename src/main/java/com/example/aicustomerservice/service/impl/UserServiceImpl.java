package com.example.aicustomerservice.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.aicustomerservice.dto.AuthResponse;
import com.example.aicustomerservice.dto.LoginRequest;
import com.example.aicustomerservice.dto.RegisterRequest;
import com.example.aicustomerservice.dto.UserProfileDTO;
import com.example.aicustomerservice.entity.User;
import com.example.aicustomerservice.mapper.UserMapper;
import com.example.aicustomerservice.service.JwtTokenService;
import com.example.aicustomerservice.service.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;

    public UserServiceImpl(
            UserMapper userMapper,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService
    ) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
    }

    @Override
    public AuthResponse register(RegisterRequest request) {
        validateRegisterRequest(request);
        User existed = findByUsername(request.username().trim());
        if (existed != null) {
            throw new IllegalArgumentException("用户名已存在");
        }

        LocalDateTime now = LocalDateTime.now();
        User user = new User();
        user.setUsername(request.username().trim());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setNickname(resolveNickname(request));
        user.setCreateTime(now);
        user.setUpdateTime(now);
        userMapper.insert(user);

        return buildAuthResponse(user);
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        if (request == null || isBlank(request.username()) || isBlank(request.password())) {
            throw new IllegalArgumentException("用户名和密码不能为空");
        }

        User user = findByUsername(request.username().trim());
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new IllegalArgumentException("用户名或密码错误");
        }

        return buildAuthResponse(user);
    }

    @Override
    public UserProfileDTO getProfile(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("用户未登录");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        return new UserProfileDTO(user.getId(), user.getUsername(), user.getNickname(), user.getCreateTime());
    }

    private void validateRegisterRequest(RegisterRequest request) {
        if (request == null || isBlank(request.username()) || isBlank(request.password())) {
            throw new IllegalArgumentException("用户名和密码不能为空");
        }
        if (request.username().trim().length() < 4) {
            throw new IllegalArgumentException("用户名长度不能少于4位");
        }
        if (request.password().length() < 6) {
            throw new IllegalArgumentException("密码长度不能少于6位");
        }
    }

    private User findByUsername(String username) {
        return userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
    }

    private String resolveNickname(RegisterRequest request) {
        if (!isBlank(request.nickname())) {
            return request.nickname().trim();
        }
        return request.username().trim();
    }

    private AuthResponse buildAuthResponse(User user) {
        return new AuthResponse(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                jwtTokenService.generateToken(user.getId(), user.getUsername())
        );
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
