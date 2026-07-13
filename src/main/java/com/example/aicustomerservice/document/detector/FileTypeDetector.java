package com.example.aicustomerservice.document.detector;

import com.example.aicustomerservice.document.config.DocumentProperties;
import com.example.aicustomerservice.document.model.DocumentType;
import com.example.aicustomerservice.document.model.PageProcessResult;
import com.example.aicustomerservice.document.parser.PdfTextExtractor;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

@Service
public class FileTypeDetector {

    private final PdfTextExtractor pdfTextExtractor;
    private final DocumentProperties properties;

    public FileTypeDetector(PdfTextExtractor pdfTextExtractor, DocumentProperties properties) {
        this.pdfTextExtractor = pdfTextExtractor;
        this.properties = properties;
    }

    public DocumentType detect(Path path, String extension, String contentType) {
        String normalizedExtension = normalize(extension);
        if ("pdf".equals(normalizedExtension)) {
            return detectPdf(path);
        }
        if (List.of("png", "jpg", "jpeg").contains(normalizedExtension)) {
            return DocumentType.TEXT_IMAGE;
        }
        return DocumentType.UNSUPPORTED;
    }

    public DocumentType detectPdf(Path path) {
        List<PageProcessResult> pages = pdfTextExtractor.extractByPage(path);
        if (pages.isEmpty()) {
            return DocumentType.SCANNED_PDF;
        }
        long scannedLikePages = pages.stream()
                .filter(page -> effectiveTextLength(page.text()) < properties.textDetection().minEffectiveCharsPerPage())
                .count();
        return scannedLikePages == pages.size() ? DocumentType.SCANNED_PDF : DocumentType.TEXT_PDF;
    }

    private int effectiveTextLength(String text) {
        if (text == null) {
            return 0;
        }
        return text.replaceAll("\\s+", "").length();
    }

    private String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).trim();
    }
}
