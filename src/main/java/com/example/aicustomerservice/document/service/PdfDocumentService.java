package com.example.aicustomerservice.document.service;

import com.example.aicustomerservice.document.model.DocumentType;
import com.example.aicustomerservice.document.model.PageProcessResult;
import com.example.aicustomerservice.document.parser.PdfTextExtractor;
import com.example.aicustomerservice.document.parser.ScannedPdfProcessor;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.List;

@Service
public class PdfDocumentService {

    private final PdfTextExtractor pdfTextExtractor;
    private final ScannedPdfProcessor scannedPdfProcessor;

    public PdfDocumentService(PdfTextExtractor pdfTextExtractor, ScannedPdfProcessor scannedPdfProcessor) {
        this.pdfTextExtractor = pdfTextExtractor;
        this.scannedPdfProcessor = scannedPdfProcessor;
    }

    public List<PageProcessResult> parse(Path pdfPath, DocumentType documentType) {
        if (documentType == DocumentType.SCANNED_PDF) {
            return scannedPdfProcessor.process(pdfPath);
        }
        return pdfTextExtractor.extractByPage(pdfPath);
    }
}
