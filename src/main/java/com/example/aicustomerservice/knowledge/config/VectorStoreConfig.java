package com.example.aicustomerservice.knowledge.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

@Configuration
@EnableConfigurationProperties(KnowledgeProperties.class)
public class VectorStoreConfig {

    @Bean
    public JdbcTemplate knowledgePgJdbcTemplate(KnowledgeProperties properties) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setUrl(properties.pgJdbcUrl());
        dataSource.setUsername(properties.pgUsername());
        dataSource.setPassword(properties.pgPassword());
        return new JdbcTemplate(dataSource);
    }

    @Bean
    public VectorStore knowledgeVectorStore(
            EmbeddingModel embeddingModel,
            JdbcTemplate knowledgePgJdbcTemplate,
            KnowledgeProperties properties
    ) {
        knowledgePgJdbcTemplate.execute("CREATE EXTENSION IF NOT EXISTS vector");

        return PgVectorStore.builder(knowledgePgJdbcTemplate, embeddingModel)
                .schemaName(properties.pgSchema())
                .vectorTableName(properties.pgTable())
                .dimensions(embeddingModel.dimensions())
                .distanceType(PgVectorStore.PgDistanceType.COSINE_DISTANCE)
                .indexType(PgVectorStore.PgIndexType.HNSW)
                .initializeSchema(true)
                .vectorTableValidationsEnabled(false)
                .build();
    }
}
