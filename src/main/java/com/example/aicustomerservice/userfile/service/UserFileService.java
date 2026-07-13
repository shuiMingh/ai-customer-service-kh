package com.example.aicustomerservice.userfile.service;

import com.example.aicustomerservice.userfile.dto.UserFileResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface UserFileService {

    UserFileResponse uploadPrivateKnowledge(Long userId, MultipartFile file);

    List<UserFileResponse> listUserFiles(Long userId);
}
