package com.example.aicustomerservice.knowledge.service.impl;

import com.example.aicustomerservice.knowledge.config.KnowledgeProperties;
import com.example.aicustomerservice.knowledge.dto.KnowledgeSearchHit;
import com.example.aicustomerservice.knowledge.dto.KnowledgeUploadResponse;
import com.example.aicustomerservice.knowledge.entity.KnowledgeDocumentEntity;
import com.example.aicustomerservice.knowledge.mapper.KnowledgeDocumentMapper;
import com.example.aicustomerservice.knowledge.service.KnowledgeService;
import com.example.aicustomerservice.userfile.entity.UserFileEntity;
import com.example.aicustomerservice.userfile.mapper.UserFileMapper;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.core.io.FileSystemResource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class KnowledgeServiceImpl implements KnowledgeService {

    private static final String DEFAULT_CATEGORY = "uncategorized";
    private static final String TYPE_PUBLIC = "public";
    private static final String TYPE_PRIVATE = "private";

    private final KnowledgeDocumentMapper knowledgeDocumentMapper;
    private final UserFileMapper userFileMapper;
    private final VectorStore knowledgeVectorStore;
    private final KnowledgeProperties knowledgeProperties;
    private final JdbcTemplate knowledgePgJdbcTemplate;
    private final TokenTextSplitter tokenTextSplitter = TokenTextSplitter.builder()
            .withChunkSize(260)
            .withMinChunkSizeChars(120)
            .withMinChunkLengthToEmbed(20)
            .withMaxNumChunks(10000)
            .withKeepSeparator(true)
            .withPunctuationMarks(List.of('.', '?', '!', '\n', '。', '？', '！', '；', ';'))
            .build();

    public KnowledgeServiceImpl(
            KnowledgeDocumentMapper knowledgeDocumentMapper,
            UserFileMapper userFileMapper,
            VectorStore knowledgeVectorStore,
            KnowledgeProperties knowledgeProperties,
            @Qualifier("knowledgePgJdbcTemplate") JdbcTemplate knowledgePgJdbcTemplate
    ) {
        this.knowledgeDocumentMapper = knowledgeDocumentMapper;
        this.userFileMapper = userFileMapper;
        this.knowledgeVectorStore = knowledgeVectorStore;
        this.knowledgeProperties = knowledgeProperties;
        this.knowledgePgJdbcTemplate = knowledgePgJdbcTemplate;
    }

    @Override
    @Transactional
    public KnowledgeUploadResponse upload(MultipartFile file) {
        return upload(file, null);
    }

    @Override
    @Transactional
    public KnowledgeUploadResponse upload(MultipartFile file, String category) {
        UploadSource source = storePublicFile(file, category);
        int chunkCount = vectorize(source);
        return new KnowledgeUploadResponse(
                source.documentId(),
                null,
                TYPE_PUBLIC,
                null,
                source.category(),
                source.fileName(),
                source.fileType(),
                chunkCount,
                "Public knowledge file uploaded and vectorized"
        );
    }

    @Override
    @Transactional
    public KnowledgeUploadResponse uploadPrivate(MultipartFile file, Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required for private knowledge");
        }
        UploadSource source = storePrivateFile(file, userId);
        int chunkCount = vectorize(source);
        return new KnowledgeUploadResponse(
                null,
                source.fileId(),
                TYPE_PRIVATE,
                userId,
                source.category(),
                source.fileName(),
                source.fileType(),
                chunkCount,
                "Private knowledge file uploaded and vectorized"
        );
    }

    @Override
    public List<KnowledgeSearchHit> search(String query) {
        return search(query, null, null, null);
    }

    @Override
    public List<KnowledgeSearchHit> search(String query, String category, Integer topK) {
        return search(query, category, topK, null);
    }

    @Override
    public List<KnowledgeSearchHit> search(String query, String category, Integer topK, Long userId) {
        if (query == null || query.isBlank()) {
            return List.of();
        }

        int requestedTopK = resolveTopK(topK);
        int candidateTopK = resolveCandidateTopK(requestedTopK);
        List<Document> candidates = new ArrayList<>();

        candidates.addAll(searchByType(query, category, candidateTopK, TYPE_PUBLIC, null));
        if (userId != null) {
            candidates.addAll(searchByType(query, category, candidateTopK, TYPE_PRIVATE, userId));
        }

        List<Document> rankedDocuments = knowledgeProperties.rerankEnabled()
                ? rerankDocuments(query, candidates, requestedTopK)
                : candidates.stream().limit(requestedTopK).toList();

        return rankedDocuments.stream()
                .map(this::toSearchHit)
                .toList();
    }

    @Override
    public int ingestDocuments(List<Document> documents) {
        if (documents == null || documents.isEmpty()) {
            return 0;
        }
        List<Document> chunks = tokenTextSplitter.apply(splitByParagraphs(documents));
        if (!chunks.isEmpty()) {
            knowledgeVectorStore.add(chunks);
        }
        return chunks.size();
    }

    @Override
    public int deleteByFileId(Long fileId, Long userId) {
        if (fileId == null || userId == null) {
            return 0;
        }
        String sql = "DELETE FROM " + knowledgeProperties.pgSchema() + "." + knowledgeProperties.pgTable()
                + " WHERE metadata->>'fileId' = ? AND metadata->>'userId' = ?";
        return knowledgePgJdbcTemplate.update(sql, String.valueOf(fileId), String.valueOf(userId));
    }

    private UploadSource storePublicFile(MultipartFile file, String category) {
        validateFile(file);
        String originalFilename = StringUtils.cleanPath(file.getOriginalFilename());
        String fileType = extractExtension(originalFilename);
        Path targetPath = prepareStoragePath(knowledgeProperties.storagePath(), originalFilename);
        String normalizedCategory = normalizeCategory(category);

        copyFile(file, targetPath);

        KnowledgeDocumentEntity entity = KnowledgeDocumentEntity.builder()
                .title(originalFilename)
                .category(normalizedCategory)
                .content("")
                .fileName(originalFilename)
                .fileType(fileType)
                .sourcePath(targetPath.toString())
                .createTime(LocalDateTime.now())
                .build();
        knowledgeDocumentMapper.insert(entity);

        return new UploadSource(
                TYPE_PUBLIC,
                entity.getId(),
                null,
                null,
                normalizedCategory,
                originalFilename,
                fileType,
                targetPath
        );
    }

    private UploadSource storePrivateFile(MultipartFile file, Long userId) {
        validateFile(file);
        String originalFilename = StringUtils.cleanPath(file.getOriginalFilename());
        String fileType = extractExtension(originalFilename);
        Path targetPath = prepareStoragePath(knowledgeProperties.privateStoragePath(), userId + "-" + originalFilename);

        copyFile(file, targetPath);

        UserFileEntity entity = UserFileEntity.builder()
                .userId(userId)
                .fileName(originalFilename)
                .fileType(fileType)
                .filePath(targetPath.toString())
                .createTime(LocalDateTime.now())
                .build();
        userFileMapper.insert(entity);

        return new UploadSource(
                TYPE_PRIVATE,
                null,
                entity.getId(),
                userId,
                "private",
                originalFilename,
                fileType,
                targetPath
        );
    }

    private int vectorize(UploadSource source) {
        List<Document> documents = readDocuments(source.filePath(), source.fileType()).stream()
                .map(document -> new Document(document.getText(), mergeMetadata(document.getMetadata(), source)))
                .toList();
        return ingestDocuments(documents);
    }

    private List<Document> searchByType(String query, String category, int topK, String type, Long userId) {
        FilterExpressionBuilder filter = new FilterExpressionBuilder();
        FilterExpressionBuilder.Op expression = filter.eq("type", type);
        String normalizedCategory = normalizeOptionalCategory(category);
        if (normalizedCategory != null) {
            expression = filter.and(expression, filter.eq("category", normalizedCategory));
        }
        if (TYPE_PRIVATE.equals(type)) {
            expression = filter.and(expression, filter.eq("userId", String.valueOf(userId)));
        }

        SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .similarityThresholdAll()
                .filterExpression(expression.build())
                .build();

        List<Document> documents = knowledgeVectorStore.similaritySearch(request);
        return documents == null ? List.of() : documents;
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file must not be empty");
        }
        String extension = extractExtension(file.getOriginalFilename());
        if (!List.of("txt", "md", "markdown", "pdf").contains(extension)) {
            throw new IllegalArgumentException("Only txt, markdown, and pdf files are supported");
        }
    }

    private String extractExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
    }

    private Path prepareStoragePath(String storagePath, String originalFilename) {
        try {
            Path storageDir = Path.of(storagePath);
            Files.createDirectories(storageDir);
            return storageDir.resolve(System.currentTimeMillis() + "-" + originalFilename);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to create knowledge storage directory", exception);
        }
    }

    private void copyFile(MultipartFile file, Path targetPath) {
        try (InputStream inputStream = file.getInputStream()) {
            Files.copy(inputStream, targetPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to save knowledge file", exception);
        }
    }

    private List<Document> readDocuments(Path targetPath, String fileType) {
        FileSystemResource resource = new FileSystemResource(targetPath);
        return switch (fileType) {
            case "pdf" -> new PagePdfDocumentReader(resource).get();
            case "md", "markdown" -> new TikaDocumentReader(resource).get();
            case "txt" -> new TextReader(resource).get();
            default -> throw new IllegalArgumentException("Unsupported file type: " + fileType);
        };
    }

    private List<Document> splitByParagraphs(List<Document> documents) {
        List<Document> chunks = new ArrayList<>();
        for (Document document : documents) {
            String text = normalizeDocumentText(document.getText());
            if (text.isBlank()) {
                continue;
            }

            Map<String, Object> metadata = new HashMap<>(document.getMetadata());
            String[] paragraphs = text.split("\\R\\s*\\R+");
            StringBuilder current = new StringBuilder();
            int chunkIndex = 0;

            for (String paragraph : paragraphs) {
                String normalizedParagraph = paragraph.trim();
                if (normalizedParagraph.isBlank()) {
                    continue;
                }

                if (!current.isEmpty()
                        && current.length() + normalizedParagraph.length() + 2 > resolveChunkSizeChars()) {
                    chunks.add(new Document(current.toString(), withChunkIndex(metadata, chunkIndex++)));
                    current = new StringBuilder(trailingOverlap(current.toString()));
                }

                if (!current.isEmpty()) {
                    current.append("\n\n");
                }
                current.append(normalizedParagraph);
            }

            if (!current.isEmpty()) {
                chunks.add(new Document(current.toString(), withChunkIndex(metadata, chunkIndex)));
            }
        }
        return chunks;
    }

    private Map<String, Object> mergeMetadata(Map<String, Object> original, UploadSource source) {
        Map<String, Object> metadata = new HashMap<>();
        if (original != null) {
            metadata.putAll(original);
        }
        metadata.put("type", source.type());
        metadata.put("knowledgeType", source.type());
        metadata.put("category", source.category());
        metadata.put("fileName", source.fileName());
        metadata.put("fileType", source.fileType());
        metadata.put("sourcePath", source.filePath().toString());
        if (source.documentId() != null) {
            metadata.put("knowledgeDocumentId", source.documentId());
        }
        if (source.fileId() != null) {
            metadata.put("fileId", source.fileId());
        }
        if (source.userId() != null) {
            metadata.put("userId", String.valueOf(source.userId()));
        }
        return metadata;
    }

    private Map<String, Object> withChunkIndex(Map<String, Object> metadata, int chunkIndex) {
        Map<String, Object> copiedMetadata = new HashMap<>(metadata);
        copiedMetadata.put("chunkIndex", chunkIndex);
        return copiedMetadata;
    }

    private String trailingOverlap(String content) {
        int overlapChars = resolveChunkOverlapChars();
        if (overlapChars == 0) {
            return "";
        }
        if (content.length() <= overlapChars) {
            return content;
        }
        return content.substring(content.length() - overlapChars).trim();
    }

    private String normalizeDocumentText(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\r\n", "\n").replace('\r', '\n').trim();
    }

    private int resolveTopK(Integer topK) {
        if (topK == null) {
            return Math.max(1, knowledgeProperties.searchTopK());
        }
        return Math.max(1, topK);
    }

    private int resolveCandidateTopK(int requestedTopK) {
        if (knowledgeProperties.candidateTopK() > 0) {
            return Math.max(requestedTopK, knowledgeProperties.candidateTopK());
        }
        return Math.max(20, requestedTopK * 8);
    }

    private int resolveChunkSizeChars() {
        return knowledgeProperties.chunkSizeChars() > 0 ? knowledgeProperties.chunkSizeChars() : 900;
    }

    private int resolveChunkOverlapChars() {
        int overlapChars = Math.max(0, knowledgeProperties.chunkOverlapChars());
        return Math.min(overlapChars, Math.max(0, resolveChunkSizeChars() - 1));
    }

    private List<Document> rerankDocuments(String query, List<Document> documents, int topK) {
        List<ScoredDocument> scoredDocuments = documents.stream()
                .map(document -> new ScoredDocument(document, rerankScore(query, document)))
                .sorted(Comparator.comparingDouble(ScoredDocument::score).reversed())
                .toList();

        Map<String, Document> bestByFile = new LinkedHashMap<>();
        for (ScoredDocument scoredDocument : scoredDocuments) {
            String fileKey = metadataValue(scoredDocument.document(), "type")
                    + ":" + metadataValue(scoredDocument.document(), "userId")
                    + ":" + metadataValue(scoredDocument.document(), "fileName");
            bestByFile.putIfAbsent(fileKey, scoredDocument.document());
        }

        List<Document> reranked = new ArrayList<>(bestByFile.values());
        Set<String> seenContentKeys = new LinkedHashSet<>();
        reranked.forEach(document -> seenContentKeys.add(contentKey(document)));

        for (ScoredDocument scoredDocument : scoredDocuments) {
            if (reranked.size() >= topK) {
                break;
            }
            if (seenContentKeys.add(contentKey(scoredDocument.document()))) {
                reranked.add(scoredDocument.document());
            }
        }

        return reranked.stream().limit(topK).toList();
    }

    private double rerankScore(String query, Document document) {
        double vectorScore = vectorScore(document);
        double lexicalScore = lexicalOverlapScore(query, document);
        double productScore = productMatchScore(query, document);
        double privateBoost = TYPE_PRIVATE.equals(metadataValue(document, "type")) ? 0.08 : 0.0;
        return vectorScore * 0.42 + lexicalScore * 0.34 + productScore * 0.16 + privateBoost;
    }

    private double vectorScore(Document document) {
        Double distance = parseDoubleMetadata(document, "distance");
        if (distance == null) {
            return 0.0;
        }
        return 1.0 / (1.0 + Math.max(0.0, distance));
    }

    private double lexicalOverlapScore(String query, Document document) {
        Set<String> queryTerms = extractTerms(query);
        if (queryTerms.isEmpty()) {
            return 0.0;
        }
        String haystack = normalizeForMatch(metadataValue(document, "fileName") + " " + document.getText());
        long hits = queryTerms.stream().filter(haystack::contains).count();
        return hits / (double) queryTerms.size();
    }

    private double productMatchScore(String query, Document document) {
        String normalizedQuery = normalizeForMatch(query);
        String haystack = normalizeForMatch(metadataValue(document, "fileName") + " " + document.getText());
        double score = 0.0;

        for (String product : List.of("x1 pro", "x1", "y2", "t8")) {
            if (normalizedQuery.contains(product) && haystack.contains(product)) {
                score += 0.35;
            }
        }
        for (String keyword : List.of("wireless charging", "nfc", "refund", "warranty", "promo", "discount", "qi")) {
            if (normalizedQuery.contains(keyword) && haystack.contains(keyword)) {
                score += 0.15;
            }
        }

        return Math.min(1.0, score);
    }

    private Set<String> extractTerms(String value) {
        String normalized = normalizeForMatch(value);
        Set<String> terms = new LinkedHashSet<>();
        for (String token : normalized.split("\\s+")) {
            if (token.length() >= 2) {
                terms.add(token);
            }
        }
        return terms;
    }

    private String normalizeForMatch(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase()
                .replace("-", " ")
                .replace("_", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private KnowledgeSearchHit toSearchHit(Document document) {
        return new KnowledgeSearchHit(
                parseLongMetadata(document, "knowledgeDocumentId"),
                parseLongMetadata(document, "fileId"),
                metadataValue(document, "type"),
                parseLongMetadata(document, "userId"),
                metadataValue(document, "category"),
                metadataValue(document, "fileName"),
                metadataValue(document, "fileType"),
                document.getText(),
                parseDoubleMetadata(document, "distance"),
                parseIntegerMetadata(document, "pageNumber")
        );
    }

    private String metadataValue(Document document, String key) {
        return document.getMetadata().getOrDefault(key, "").toString();
    }

    private String contentKey(Document document) {
        return metadataValue(document, "type") + "::"
                + metadataValue(document, "userId") + "::"
                + metadataValue(document, "fileName") + "::"
                + normalizeDocumentText(document.getText());
    }

    private String normalizeCategory(String category) {
        String normalized = normalizeOptionalCategory(category);
        return normalized == null ? DEFAULT_CATEGORY : normalized;
    }

    private String normalizeOptionalCategory(String category) {
        if (category == null || category.isBlank()) {
            return null;
        }
        return category.trim();
    }

    private Long parseLongMetadata(Document document, String key) {
        Object value = document.getMetadata().get(key);
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        return Long.parseLong(value.toString());
    }

    private Double parseDoubleMetadata(Document document, String key) {
        Object value = document.getMetadata().get(key);
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        return Double.parseDouble(value.toString());
    }

    private Integer parseIntegerMetadata(Document document, String key) {
        Object value = document.getMetadata().get(key);
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        return Integer.parseInt(value.toString());
    }

    private record UploadSource(
            String type,
            Long documentId,
            Long fileId,
            Long userId,
            String category,
            String fileName,
            String fileType,
            Path filePath
    ) {
    }

    private record ScoredDocument(Document document, double score) {
    }
}
