package com.example.aicustomerservice.userfile.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.aicustomerservice.knowledge.dto.KnowledgeUploadResponse;
import com.example.aicustomerservice.knowledge.service.KnowledgeService;
import com.example.aicustomerservice.userfile.dto.UserFileResponse;
import com.example.aicustomerservice.userfile.entity.UserFileEntity;
import com.example.aicustomerservice.userfile.mapper.UserFileMapper;
import com.example.aicustomerservice.userfile.service.UserFileService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
public class UserFileServiceImpl implements UserFileService {

    private final UserFileMapper userFileMapper;
    private final KnowledgeService knowledgeService;

    public UserFileServiceImpl(UserFileMapper userFileMapper, KnowledgeService knowledgeService) {
        this.userFileMapper = userFileMapper;
        this.knowledgeService = knowledgeService;
    }

    @Override
    public UserFileResponse uploadPrivateKnowledge(Long userId, MultipartFile file) {
        if (userId == null) {
            throw new IllegalArgumentException("Login is required to upload private knowledge files");
        }
        KnowledgeUploadResponse uploadResponse = knowledgeService.uploadPrivate(file, userId);
        UserFileEntity entity = userFileMapper.selectById(uploadResponse.fileId());
        return toResponse(entity, uploadResponse.chunkCount());
    }

    @Override
    public List<UserFileResponse> listUserFiles(Long userId) {
        if (userId == null) {
            return List.of();
        }
        return userFileMapper.selectList(
                        new LambdaQueryWrapper<UserFileEntity>()
                                .eq(UserFileEntity::getUserId, userId)
                                .orderByDesc(UserFileEntity::getCreateTime)
                                .orderByDesc(UserFileEntity::getId)
                ).stream()
                .map(entity -> toResponse(entity, null))
                .toList();
    }

    private UserFileResponse toResponse(UserFileEntity entity, Integer chunkCount) {
        return new UserFileResponse(
                entity.getId(),
                entity.getUserId(),
                entity.getFileName(),
                entity.getFileType(),
                entity.getFilePath(),
                entity.getCreateTime(),
                chunkCount
        );
    }
}
