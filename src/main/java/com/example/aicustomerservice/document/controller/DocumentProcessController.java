package com.example.aicustomerservice.document.controller;

import com.example.aicustomerservice.document.model.DocumentProcessResult;
import com.example.aicustomerservice.document.service.DocumentProcessService;
import com.example.aicustomerservice.dto.ApiResponse;
import com.example.aicustomerservice.service.JwtAuthenticationFilter;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/documents")
public class DocumentProcessController {

    private final DocumentProcessService documentProcessService;

    public DocumentProcessController(DocumentProcessService documentProcessService) {
        this.documentProcessService = documentProcessService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<DocumentProcessResult> upload(
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "true") boolean saveToKnowledgeBase,
            @RequestParam(defaultValue = "private") String knowledgeType,
            @RequestParam(required = false) String sessionId,
            Authentication authentication
    ) {
        return ApiResponse.success(documentProcessService.createUploadTask(
                currentUserId(authentication),
                file,
                saveToKnowledgeBase,
                knowledgeType,
                sessionId
        ));
    }

    @GetMapping("/{fileId}/status")
    public ApiResponse<DocumentProcessResult> status(@PathVariable Long fileId, Authentication authentication) {
        return ApiResponse.success(documentProcessService.getStatus(fileId, currentUserId(authentication)));
    }

    @GetMapping("/{fileId}/preview")
    public ApiResponse<DocumentProcessResult> preview(@PathVariable Long fileId, Authentication authentication) {
        return ApiResponse.success(documentProcessService.preview(fileId, currentUserId(authentication)));
    }

    @DeleteMapping("/{fileId}")
    public ApiResponse<Void> delete(@PathVariable Long fileId, Authentication authentication) {
        documentProcessService.delete(fileId, currentUserId(authentication));
        return ApiResponse.success(null);
    }

    private Long currentUserId(Authentication authentication) {
        if (authentication == null || authentication.getPrincipal() == null) {
            throw new IllegalArgumentException("Login is required");
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof JwtAuthenticationFilter.AuthenticatedUser user) {
            return user.userId();
        }
        throw new IllegalArgumentException("Login is required");
    }
}
