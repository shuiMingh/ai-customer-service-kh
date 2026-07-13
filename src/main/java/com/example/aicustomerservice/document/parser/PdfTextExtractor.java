package com.example.aicustomerservice.document.parser;

import com.example.aicustomerservice.document.exception.DocumentProcessException;
import com.example.aicustomerservice.document.model.PageProcessResult;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Service
public class PdfTextExtractor {

    public List<PageProcessResult> extractByPage(Path pdfPath) {
        try (PDDocument document = Loader.loadPDF(pdfPath.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            List<PageProcessResult> pages = new ArrayList<>();
            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String text = stripper.getText(document);
                pages.add(new PageProcessResult(page, text == null ? "" : text, null, "TEXT", true, null));
            }
            return pages;
        } catch (Exception exception) {
            throw new DocumentProcessException("Failed to extract PDF text: " + pdfPath, exception);
        }
    }

    public int countPages(Path pdfPath) {
        try (PDDocument document = Loader.loadPDF(pdfPath.toFile())) {
            return document.getNumberOfPages();
        } catch (Exception exception) {
            throw new DocumentProcessException("Failed to count PDF pages: " + pdfPath, exception);
        }
    }
}
