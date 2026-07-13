package com.example.aicustomerservice.knowledge;

import com.example.aicustomerservice.knowledge.dto.KnowledgeSearchHit;
import com.example.aicustomerservice.knowledge.service.KnowledgeService;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

class RagEvaluator {

    private static final int[] TOP_KS = {1, 3, 5};

    private final KnowledgeService knowledgeService;

    RagEvaluator(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    EvaluationReport evaluate(List<EvaluationCase> cases) {
        return evaluate(cases, Set.of());
    }

    EvaluationReport evaluate(List<EvaluationCase> cases, Set<String> corpusFileNames) {
        List<EvaluationRow> rows = new ArrayList<>();
        int maxTopK = Arrays.stream(TOP_KS).max().orElse(5);

        for (EvaluationCase evaluationCase : cases) {
            List<KnowledgeSearchHit> hits = knowledgeService.search(
                    evaluationCase.query(),
                    evaluationCase.expectedCategory(),
                    maxTopK
            );
            rows.add(evaluateCase(evaluationCase, filterCorpus(hits, corpusFileNames)));
        }

        EvaluationReport report = summarize(rows);
        printReport(report);
        return report;
    }

    private List<KnowledgeSearchHit> filterCorpus(List<KnowledgeSearchHit> hits, Set<String> corpusFileNames) {
        if (corpusFileNames == null || corpusFileNames.isEmpty()) {
            return hits;
        }
        return hits.stream()
                .filter(hit -> corpusFileNames.contains(hit.fileName()))
                .toList();
    }

    private EvaluationRow evaluateCase(EvaluationCase evaluationCase, List<KnowledgeSearchHit> hits) {
        List<KMetric> metrics = new ArrayList<>();
        for (int topK : TOP_KS) {
            List<KnowledgeSearchHit> topHits = hits.stream().limit(topK).toList();
            metrics.add(evaluateAtK(evaluationCase, topHits, topK));
        }
        return new EvaluationRow(evaluationCase, hits, metrics);
    }

    private KMetric evaluateAtK(EvaluationCase evaluationCase, List<KnowledgeSearchHit> hits, int topK) {
        Set<String> relevantFileNames = new HashSet<>(evaluationCase.relevantFileNames());
        Set<String> matchedRelevantFileNames = new HashSet<>();
        int crossCategoryCount = 0;

        for (KnowledgeSearchHit hit : hits) {
            if (relevantFileNames.contains(hit.fileName())) {
                matchedRelevantFileNames.add(hit.fileName());
            }
            if (!evaluationCase.expectedCategory().equals(hit.category())) {
                crossCategoryCount++;
            }
        }

        double recall = relevantFileNames.isEmpty()
                ? 1.0
                : matchedRelevantFileNames.size() / (double) relevantFileNames.size();
        double hitRate = matchedRelevantFileNames.isEmpty() ? 0.0 : 1.0;
        double crossCategoryNoiseRate = hits.isEmpty() ? 0.0 : crossCategoryCount / (double) hits.size();

        return new KMetric(topK, recall, hitRate, crossCategoryNoiseRate);
    }

    private EvaluationReport summarize(List<EvaluationRow> rows) {
        List<KMetric> summaryMetrics = new ArrayList<>();
        for (int topK : TOP_KS) {
            double recallSum = 0;
            double hitRateSum = 0;
            double noiseSum = 0;
            for (EvaluationRow row : rows) {
                KMetric metric = row.metricAt(topK);
                recallSum += metric.recall();
                hitRateSum += metric.hitRate();
                noiseSum += metric.crossCategoryNoiseRate();
            }
            int rowCount = Math.max(1, rows.size());
            summaryMetrics.add(new KMetric(
                    topK,
                    recallSum / rowCount,
                    hitRateSum / rowCount,
                    noiseSum / rowCount
            ));
        }
        return new EvaluationReport(rows, summaryMetrics);
    }

    private void printReport(EvaluationReport report) {
        for (EvaluationRow row : report.rows()) {
            System.out.printf(
                    Locale.ROOT,
                    "query=%s, category=%s, %s, hits=%s%n",
                    row.evaluationCase().query(),
                    row.evaluationCase().expectedCategory(),
                    row.metricsText(),
                    row.hits().stream().map(hit -> hit.category() + "/" + hit.fileName()).toList()
            );
        }
        System.out.printf(Locale.ROOT, "summary: %s%n", report.summaryText());
    }

    record EvaluationCase(
            String query,
            String expectedCategory,
            Integer topK,
            List<String> relevantFileNames
    ) {
    }

    record EvaluationReport(List<EvaluationRow> rows, List<KMetric> summaryMetrics) {

        KMetric summaryAt(int topK) {
            return summaryMetrics.stream()
                    .filter(metric -> metric.topK() == topK)
                    .findFirst()
                    .orElseThrow();
        }

        String summaryText() {
            return summaryMetrics.stream()
                    .map(KMetric::summaryText)
                    .toList()
                    .toString();
        }
    }

    record EvaluationRow(EvaluationCase evaluationCase, List<KnowledgeSearchHit> hits, List<KMetric> metrics) {

        KMetric metricAt(int topK) {
            return metrics.stream()
                    .filter(metric -> metric.topK() == topK)
                    .findFirst()
                    .orElseThrow();
        }

        String metricsText() {
            return metrics.stream()
                    .map(KMetric::caseText)
                    .toList()
                    .toString();
        }
    }

    record KMetric(int topK, double recall, double hitRate, double crossCategoryNoiseRate) {

        String caseText() {
            return String.format(
                    Locale.ROOT,
                    "recall@%d=%.2f hit@%d=%.2f noise@%d=%.2f",
                    topK,
                    recall,
                    topK,
                    hitRate,
                    topK,
                    crossCategoryNoiseRate
            );
        }

        String summaryText() {
            return String.format(
                    Locale.ROOT,
                    "avgRecall@%d=%.2f hitRate@%d=%.2f avgNoise@%d=%.2f",
                    topK,
                    recall,
                    topK,
                    hitRate,
                    topK,
                    crossCategoryNoiseRate
            );
        }
    }
}
