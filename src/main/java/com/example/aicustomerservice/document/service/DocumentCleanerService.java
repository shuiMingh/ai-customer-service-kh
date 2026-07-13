package com.example.aicustomerservice.document.service;

import com.example.aicustomerservice.document.model.PageProcessResult;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class DocumentCleanerService {

    public List<PageProcessResult> cleanPages(List<PageProcessResult> pages) {
        if (pages == null || pages.isEmpty()) {
            return List.of();
        }
        List<PageProcessResult> cleaned = new ArrayList<>();
        for (PageProcessResult page : pages) {
            cleaned.add(new PageProcessResult(
                    page.pageNumber(),
                    cleanText(page.text()),
                    page.ocrConfidence(),
                    page.processType(),
                    page.success(),
                    page.errorMessage()
            ));
        }
        return cleaned;
    }

    public String cleanText(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        normalized = normalized.replaceAll("[ \\t]{2,}", " ");
        normalized = normalized.replaceAll("(?m)^\\s*第?\\s*\\d+\\s*页\\s*$", "");
        normalized = normalized.replaceAll("(?m)^\\s*Page\\s+\\d+\\s*(of\\s+\\d+)?\\s*$", "");
        normalized = normalized.replaceAll("([\\u4e00-\\u9fa5])\\n([\\u4e00-\\u9fa5，。；：！？、])", "$1$2");
        normalized = normalized.replaceAll("\\n{3,}", "\n\n");
        return normalized.trim();
    }
}
