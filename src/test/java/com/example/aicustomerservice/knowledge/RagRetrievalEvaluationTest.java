package com.example.aicustomerservice.knowledge;

import com.example.aicustomerservice.knowledge.service.KnowledgeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@EnabledIfSystemProperty(named = "rag.eval", matches = "true")
class RagRetrievalEvaluationTest {

    @Autowired
    private KnowledgeService knowledgeService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void evaluateCategoryFilteredRetrieval() throws IOException {
        EvaluationSuite suite = loadSuite();
        seedDocuments(suite.seedDocuments());
        Set<String> corpusFileNames = suite.seedDocuments().stream()
                .map(SeedDocument::fileName)
                .collect(Collectors.toSet());

        RagEvaluator.EvaluationReport report = new RagEvaluator(knowledgeService).evaluate(suite.cases(), corpusFileNames);

        assertThat(report.summaryAt(5).hitRate()).isGreaterThan(0.0);
    }

    private EvaluationSuite loadSuite() throws IOException {
        ClassPathResource resource = new ClassPathResource("rag-eval-cases.json");
        try (InputStream inputStream = resource.getInputStream()) {
            return objectMapper.readValue(inputStream, EvaluationSuite.class);
        }
    }

    private void seedDocuments(List<SeedDocument> seedDocuments) throws IOException {
        for (SeedDocument seedDocument : seedDocuments) {
            ClassPathResource resource = new ClassPathResource(seedDocument.classpath());
            try (InputStream inputStream = resource.getInputStream()) {
                MockMultipartFile file = new MockMultipartFile(
                        "file",
                        seedDocument.fileName(),
                        "text/markdown",
                        inputStream
                );
                knowledgeService.upload(file, seedDocument.category());
            }
        }
    }

    private record EvaluationSuite(List<SeedDocument> seedDocuments, List<RagEvaluator.EvaluationCase> cases) {
    }

    private record SeedDocument(String classpath, String fileName, String category) {
    }
}
