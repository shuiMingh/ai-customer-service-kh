package com.example.aicustomerservice.knowledge;

import com.example.aicustomerservice.knowledge.service.KnowledgeService;
import com.example.aicustomerservice.knowledge.config.KnowledgeProperties;
import com.example.aicustomerservice.knowledge.dto.KnowledgeUploadResponse;
import com.example.aicustomerservice.knowledge.entity.KnowledgeDocumentEntity;
import com.example.aicustomerservice.knowledge.mapper.KnowledgeDocumentMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@EnabledIfSystemProperty(named = "rag.eval", matches = "true")
class RagRetrievalEvaluationTest {

    @Autowired
    private KnowledgeService knowledgeService;

    @Autowired
    private KnowledgeDocumentMapper knowledgeDocumentMapper;

    @Autowired
    @Qualifier("knowledgePgJdbcTemplate")
    private JdbcTemplate knowledgePgJdbcTemplate;

    @Autowired
    private KnowledgeProperties knowledgeProperties;

    private final List<SeededDocument> seededDocuments = new ArrayList<>();

    @Test
    void evaluateBlindRetrievalAgainstHardBenchmark() throws IOException {
        HardRagBenchmark.Suite suite = HardRagBenchmark.create();
        seedDocuments(suite.seedDocuments());
        Set<String> corpusFileNames = suite.seedDocuments().stream()
                .map(HardRagBenchmark.SeedDocument::fileName)
                .collect(Collectors.toSet());

        RagEvaluator.EvaluationReport report = new RagEvaluator(knowledgeService)
                .evaluate(suite.cases(), corpusFileNames, false);

        assertThat(report.summaryAt(5).hitRate()).isGreaterThan(0.0);
        assertThat(report.summaryAt(5).reciprocalRank()).isGreaterThan(0.0);
        assertThat(report.summaryAt(5).ndcg()).isGreaterThan(0.0);
    }

    private void seedDocuments(List<HardRagBenchmark.SeedDocument> seedDocuments) throws IOException {
        for (HardRagBenchmark.SeedDocument seedDocument : seedDocuments) {
            MockMultipartFile file = new MockMultipartFile(
                    "file",
                    seedDocument.fileName(),
                    "text/markdown",
                    seedDocument.content().getBytes(java.nio.charset.StandardCharsets.UTF_8)
            );
            KnowledgeUploadResponse response = knowledgeService.upload(file, seedDocument.category());
            KnowledgeDocumentEntity entity = knowledgeDocumentMapper.selectById(response.documentId());
            seededDocuments.add(new SeededDocument(response.documentId(), Path.of(entity.getSourcePath())));
        }
    }

    @AfterEach
    void cleanUpSeededDocuments() throws IOException {
        String deleteVectorSql = "DELETE FROM " + knowledgeProperties.pgSchema() + "." + knowledgeProperties.pgTable()
                + " WHERE metadata->>'knowledgeDocumentId' = ?";
        for (SeededDocument seededDocument : seededDocuments) {
            knowledgePgJdbcTemplate.update(deleteVectorSql, String.valueOf(seededDocument.documentId()));
            knowledgeDocumentMapper.deleteById(seededDocument.documentId());
            Files.deleteIfExists(seededDocument.path());
        }
        seededDocuments.clear();
    }

    private record SeededDocument(Long documentId, Path path) {
    }
}
