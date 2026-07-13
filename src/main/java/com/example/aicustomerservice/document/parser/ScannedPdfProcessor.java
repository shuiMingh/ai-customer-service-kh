package com.example.aicustomerservice.document.parser;

import com.example.aicustomerservice.document.config.DocumentProperties;
import com.example.aicustomerservice.document.exception.DocumentProcessException;
import com.example.aicustomerservice.document.model.PageProcessResult;
import com.example.aicustomerservice.document.ocr.OcrResult;
import com.example.aicustomerservice.document.ocr.OcrService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Service;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Service
public class ScannedPdfProcessor {

    private final OcrService ocrService;
    private final DocumentProperties properties;

    public ScannedPdfProcessor(OcrService ocrService, DocumentProperties properties) {
        this.ocrService = ocrService;
        this.properties = properties;
    }

    public List<PageProcessResult> process(Path pdfPath) {
        try (PDDocument document = Loader.loadPDF(pdfPath.toFile())) {
            PDFRenderer renderer = new PDFRenderer(document);
            List<PageProcessResult> pages = new ArrayList<>();
            for (int index = 0; index < document.getNumberOfPages(); index++) {
                int pageNumber = index + 1;
                try {
                    BufferedImage image = renderer.renderImageWithDPI(index, properties.ocr().renderDpi(), ImageType.RGB);
                    OcrResult ocrResult = ocrService.recognize(image);
                    pages.add(new PageProcessResult(
                            pageNumber,
                            ocrResult.text(),
                            ocrResult.confidence(),
                            "OCR",
                            ocrResult.success(),
                            ocrResult.errorMessage()
                    ));
                    image.flush();
                } catch (Exception pageException) {
                    pages.add(new PageProcessResult(pageNumber, "", 0.0, "OCR", false, pageException.getMessage()));
                }
            }
            return pages;
        } catch (Exception exception) {
            throw new DocumentProcessException("Failed to OCR scanned PDF: " + pdfPath, exception);
        }
    }
}
