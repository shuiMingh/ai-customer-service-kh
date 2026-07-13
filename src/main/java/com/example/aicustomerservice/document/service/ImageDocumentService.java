package com.example.aicustomerservice.document.service;

import com.example.aicustomerservice.document.exception.DocumentProcessException;
import com.example.aicustomerservice.document.model.PageProcessResult;
import com.example.aicustomerservice.document.ocr.OcrResult;
import com.example.aicustomerservice.document.ocr.OcrService;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;

@Service
public class ImageDocumentService {

    private final OcrService ocrService;

    public ImageDocumentService(OcrService ocrService) {
        this.ocrService = ocrService;
    }

    public List<PageProcessResult> parse(Path imagePath) {
        try {
            BufferedImage image = ImageIO.read(imagePath.toFile());
            if (image == null) {
                throw new DocumentProcessException("Unsupported or corrupted image: " + imagePath);
            }
            OcrResult result = ocrService.recognize(image);
            image.flush();
            return List.of(new PageProcessResult(
                    1,
                    result.text(),
                    result.confidence(),
                    "OCR",
                    result.success(),
                    result.errorMessage()
            ));
        } catch (DocumentProcessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new DocumentProcessException("Failed to OCR image: " + imagePath, exception);
        }
    }
}
