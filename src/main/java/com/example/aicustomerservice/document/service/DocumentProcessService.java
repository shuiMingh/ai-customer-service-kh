package com.example.aicustomerservice.document.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.aicustomerservice.document.config.DocumentProperties;
import com.example.aicustomerservice.document.detector.FileTypeDetector;
import com.example.aicustomerservice.document.exception.DocumentProcessException;
import com.example.aicustomerservice.document.model.DocumentProcessResult;
import com.example.aicustomerservice.document.model.DocumentProcessStatus;
import com.example.aicustomerservice.document.model.DocumentType;
import com.example.aicustomerservice.document.model.PageProcessResult;
import com.example.aicustomerservice.userfile.entity.UserFileEntity;
import com.example.aicustomerservice.userfile.mapper.UserFileMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;

@Service
public class DocumentProcessService {

    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of("pdf", "png", "jpg", "jpeg");
    private static final Set<String> SUPPORTED_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/png",
            "image/jpeg"
    );

    private final UserFileMapper userFileMapper;
    private final DocumentProperties properties;
    private final FileTypeDetector fileTypeDetector;
    private final PdfDocumentService pdfDocumentService;
    private final ImageDocumentService imageDocumentService;
    private final DocumentCleanerService cleanerService;
    private final DocumentIngestService documentIngestService;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final Executor documentTaskExecutor;

    public DocumentProcessService(
            UserFileMapper userFileMapper,
            DocumentProperties properties,
            FileTypeDetector fileTypeDetector,
            PdfDocumentService pdfDocumentService,
            ImageDocumentService imageDocumentService,
            DocumentCleanerService cleanerService,
            DocumentIngestService documentIngestService,
            StringRedisTemplate stringRedisTemplate,
            ObjectMapper objectMapper,
            @Qualifier("documentTaskExecutor") Executor documentTaskExecutor
    ) {
        this.userFileMapper = userFileMapper;
        this.properties = properties;
        this.fileTypeDetector = fileTypeDetector;
        this.pdfDocumentService = pdfDocumentService;
        this.imageDocumentService = imageDocumentService;
        this.cleanerService = cleanerService;
        this.documentIngestService = documentIngestService;
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
        this.documentTaskExecutor = documentTaskExecutor;
    }

    @Transactional
    public DocumentProcessResult createUploadTask(
            Long userId,
            MultipartFile file,
            boolean saveToKnowledgeBase,
            String knowledgeType,
            String sessionId
    ) {
        if (userId == null) {
            throw new DocumentProcessException("Login is required to upload documents");
        }
        validateUpload(file, knowledgeType);
        Path storedPath = storeFile(userId, file);
        String originalName = safeOriginalName(file);
        String extension = extension(originalName);
        LocalDateTime now = LocalDateTime.now();
        UserFileEntity entity = UserFileEntity.builder()
                .userId(userId)
                .fileName(originalName)
                .fileType(extension)
                .filePath(storedPath.toString())
                .processStatus(DocumentProcessStatus.UPLOADED.name())
                .chunkCount(0)
                .pageCount(0)
                .createTime(now)
                .updateTime(now)
                .build();
        userFileMapper.insert(entity);

        documentTaskExecutor.execute(() -> process(entity.getId(), saveToKnowledgeBase, "private", sessionId));
        return toResult(entity, DocumentType.UNSUPPORTED, List.of());
    }

    public void process(Long fileId, boolean saveToKnowledgeBase, String knowledgeType, String sessionId) {
        UserFileEntity file = userFileMapper.selectById(fileId);
        if (file == null) {
            return;
        }
        try {
            updateStatus(fileId, DocumentProcessStatus.DETECTING, null, null, null);
            Path filePath = Path.of(file.getFilePath());
            DocumentType documentType = fileTypeDetector.detect(filePath, file.getFileType(), null);
            if (documentType == DocumentType.UNSUPPORTED) {
                updateStatus(fileId, DocumentProcessStatus.FAILED, "Unsupported document type", null, null);
                return;
            }

            updateStatus(fileId, documentType == DocumentType.SCANNED_PDF || documentType == DocumentType.TEXT_IMAGE
                    ? DocumentProcessStatus.OCR_PROCESSING
                    : DocumentProcessStatus.PARSING, null, null, null);

            List<PageProcessResult> pages = parsePages(filePath, documentType);
            updateStatus(fileId, DocumentProcessStatus.TEXT_CLEANING, null, pages.size(), null);
            List<PageProcessResult> cleanedPages = cleanerService.cleanPages(pages);
            savePreview(fileId, cleanedPages, saveToKnowledgeBase);

            boolean hasText = cleanedPages.stream()
                    .filter(PageProcessResult::success)
                    .anyMatch(page -> page.text() != null && !page.text().isBlank());
            if (!hasText) {
                updateStatus(fileId, DocumentProcessStatus.NEED_VISION_PROCESSING,
                        "OCR did not extract effective text; vision processing is required.", cleanedPages.size(), 0);
                cleanupTemporaryFile(file, saveToKnowledgeBase);
                return;
            }

            int chunkCount = 0;
            if (saveToKnowledgeBase) {
                updateStatus(fileId, DocumentProcessStatus.CHUNKING, null, cleanedPages.size(), null);
                updateStatus(fileId, DocumentProcessStatus.EMBEDDING, null, cleanedPages.size(), null);
                chunkCount = documentIngestService.ingest(
                        cleanedPages,
                        file.getUserId(),
                        fileId,
                        file.getFileName(),
                        knowledgeType,
                        documentType
                );
            }

            updateStatus(fileId, DocumentProcessStatus.COMPLETED, null, cleanedPages.size(), chunkCount);
            cleanupTemporaryFile(file, saveToKnowledgeBase);
        } catch (Exception exception) {
            updateStatus(fileId, DocumentProcessStatus.FAILED, exception.getMessage(), null, null);
            UserFileEntity failedFile = userFileMapper.selectById(fileId);
            if (failedFile != null) {
                cleanupTemporaryFile(failedFile, saveToKnowledgeBase);
            }
        }
    }

    public DocumentProcessResult getStatus(Long fileId, Long userId) {
        UserFileEntity file = requireOwnedFile(fileId, userId);
        return toResult(file, DocumentType.UNSUPPORTED, List.of());
    }

    public DocumentProcessResult preview(Long fileId, Long userId) {
        UserFileEntity file = requireOwnedFile(fileId, userId);
        return toResult(file, DocumentType.UNSUPPORTED, loadPreview(fileId));
    }

    @Transactional
    public void delete(Long fileId, Long userId) {
        UserFileEntity file = requireOwnedFile(fileId, userId);
        documentIngestService.deletePrivateVectors(fileId, userId);
        try {
            Files.deleteIfExists(Path.of(file.getFilePath()));
        } catch (Exception exception) {
            throw new DocumentProcessException("Failed to delete original document file", exception);
        }
        stringRedisTemplate.delete(previewKey(fileId));
        userFileMapper.deleteById(fileId);
    }

    private List<PageProcessResult> parsePages(Path filePath, DocumentType documentType) {
        if (documentType == DocumentType.TEXT_PDF || documentType == DocumentType.SCANNED_PDF) {
            return pdfDocumentService.parse(filePath, documentType);
        }
        if (documentType == DocumentType.TEXT_IMAGE) {
            return imageDocumentService.parse(filePath);
        }
        return List.of();
    }

    private void validateUpload(MultipartFile file, String knowledgeType) {
        if (file == null || file.isEmpty()) {
            throw new DocumentProcessException("Uploaded document must not be empty");
        }
        if (file.getSize() > properties.maxFileSizeMb() * 1024L * 1024L) {
            throw new DocumentProcessException("Uploaded document exceeds max size: " + properties.maxFileSizeMb() + "MB");
        }
        if ("public".equalsIgnoreCase(knowledgeType)) {
            throw new DocumentProcessException("Normal users cannot upload public knowledge documents");
        }
        String extension = extension(safeOriginalName(file));
        if (!SUPPORTED_EXTENSIONS.contains(extension)) {
            throw new DocumentProcessException("Unsupported document extension: " + extension);
        }
        String contentType = file.getContentType();
        if (contentType != null && !contentType.isBlank() && !SUPPORTED_CONTENT_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new DocumentProcessException("Unsupported document MIME type: " + contentType);
        }
    }

    private Path storeFile(Long userId, MultipartFile file) {
        try {
            String originalName = safeOriginalName(file);
            String extension = extension(originalName);
            Path userDir = Path.of(properties.uploadDir()).toAbsolutePath().normalize().resolve(String.valueOf(userId));
            Files.createDirectories(userDir);
            Path target = userDir.resolve(UUID.randomUUID() + "." + extension).normalize();
            if (!target.startsWith(userDir)) {
                throw new DocumentProcessException("Invalid document path");
            }
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return target;
        } catch (DocumentProcessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new DocumentProcessException("Failed to save uploaded document", exception);
        }
    }

    private UserFileEntity requireOwnedFile(Long fileId, Long userId) {
        if (fileId == null || userId == null) {
            throw new DocumentProcessException("fileId and userId are required");
        }
        UserFileEntity file = userFileMapper.selectOne(
                new LambdaQueryWrapper<UserFileEntity>()
                        .eq(UserFileEntity::getId, fileId)
                        .eq(UserFileEntity::getUserId, userId)
                        .last("limit 1")
        );
        if (file == null) {
            throw new DocumentProcessException("Document not found or access denied");
        }
        return file;
    }

    private void updateStatus(Long fileId, DocumentProcessStatus status, String errorMessage, Integer pageCount, Integer chunkCount) {
        LambdaUpdateWrapper<UserFileEntity> wrapper = new LambdaUpdateWrapper<UserFileEntity>()
                .eq(UserFileEntity::getId, fileId)
                .set(UserFileEntity::getProcessStatus, status.name())
                .set(UserFileEntity::getErrorMessage, errorMessage)
                .set(UserFileEntity::getUpdateTime, LocalDateTime.now());
        if (pageCount != null) {
            wrapper.set(UserFileEntity::getPageCount, pageCount);
        }
        if (chunkCount != null) {
            wrapper.set(UserFileEntity::getChunkCount, chunkCount);
        }
        userFileMapper.update(null, wrapper);
    }

    private void savePreview(Long fileId, List<PageProcessResult> pages, boolean permanent) {
        try {
            String json = objectMapper.writeValueAsString(pages);
            if (permanent) {
                stringRedisTemplate.opsForValue().set(previewKey(fileId), json);
            } else {
                stringRedisTemplate.opsForValue().set(previewKey(fileId), json, Duration.ofMinutes(properties.temporary().ttlMinutes()));
            }
        } catch (Exception exception) {
            throw new DocumentProcessException("Failed to save OCR preview", exception);
        }
    }

    private void cleanupTemporaryFile(UserFileEntity file, boolean saveToKnowledgeBase) {
        if (saveToKnowledgeBase || file == null || file.getFilePath() == null) {
            return;
        }
        try {
            Files.deleteIfExists(Path.of(file.getFilePath()));
        } catch (Exception exception) {
            updateStatus(file.getId(), DocumentProcessStatus.FAILED,
                    "Temporary file cleanup failed: " + exception.getMessage(), null, null);
        }
    }

    private List<PageProcessResult> loadPreview(Long fileId) {
        try {
            String json = stringRedisTemplate.opsForValue().get(previewKey(fileId));
            if (json == null || json.isBlank()) {
                return List.of();
            }
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (Exception exception) {
            throw new DocumentProcessException("Failed to load OCR preview", exception);
        }
    }

    private DocumentProcessResult toResult(UserFileEntity file, DocumentType documentType, List<PageProcessResult> pages) {
        int successPages = (int) pages.stream().filter(PageProcessResult::success).count();
        int failedPages = pages.size() - successPages;
        return new DocumentProcessResult(
                file.getId(),
                file.getFileName(),
                documentType,
                parseStatus(file.getProcessStatus()),
                file.getPageCount() == null ? pages.size() : file.getPageCount(),
                successPages,
                failedPages,
                file.getChunkCount() == null ? 0 : file.getChunkCount(),
                file.getErrorMessage(),
                pages
        );
    }

    private DocumentProcessStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return DocumentProcessStatus.UPLOADED;
        }
        return DocumentProcessStatus.valueOf(status);
    }

    private String previewKey(Long fileId) {
        return "document:preview:" + fileId;
    }

    private String safeOriginalName(MultipartFile file) {
        String filename = StringUtils.cleanPath(file.getOriginalFilename() == null ? "document" : file.getOriginalFilename());
        return filename.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    private String extension(String filename) {
        int index = filename.lastIndexOf('.');
        if (index < 0) {
            return "";
        }
        return filename.substring(index + 1).toLowerCase(Locale.ROOT);
    }
}
