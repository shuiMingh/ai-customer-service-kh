package com.example.aicustomerservice.knowledge.controller;

import com.example.aicustomerservice.dto.ApiResponse;
import com.example.aicustomerservice.knowledge.dto.KnowledgeSearchHit;
import com.example.aicustomerservice.knowledge.dto.KnowledgeSearchRequest;
import com.example.aicustomerservice.knowledge.dto.KnowledgeUploadResponse;
import com.example.aicustomerservice.knowledge.service.KnowledgeService;
import com.example.aicustomerservice.service.JwtAuthenticationFilter;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    public KnowledgeController(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<KnowledgeUploadResponse> upload(
            @RequestPart("file") MultipartFile file,
            @RequestPart(value = "category", required = false) String category
    ) {
        return ApiResponse.success(knowledgeService.upload(file, category));
    }

    @PostMapping("/search")
    public ApiResponse<List<KnowledgeSearchHit>> search(
            @Valid @RequestBody KnowledgeSearchRequest request,
            Authentication authentication
    ) {
        Long userId = request.userId() == null ? extractUserId(authentication) : request.userId();
        return ApiResponse.success(knowledgeService.search(request.query(), request.category(), request.topK(), userId));
    }

    private Long extractUserId(Authentication authentication) {
        if (authentication == null || authentication.getPrincipal() == null) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof JwtAuthenticationFilter.AuthenticatedUser authenticatedUser) {
            return authenticatedUser.userId();
        }
        return null;
    }
}
