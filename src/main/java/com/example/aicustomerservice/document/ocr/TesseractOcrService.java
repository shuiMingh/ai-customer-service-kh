package com.example.aicustomerservice.document.ocr;

import com.example.aicustomerservice.document.config.DocumentProperties;
import net.sourceforge.tess4j.ITessAPI;
import net.sourceforge.tess4j.ITesseract;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import net.sourceforge.tess4j.Word;
import org.springframework.stereotype.Service;

import java.awt.image.BufferedImage;
import java.util.List;

@Service
public class TesseractOcrService implements OcrService {

    private final DocumentProperties properties;

    public TesseractOcrService(DocumentProperties properties) {
        this.properties = properties;
    }

    @Override
    public OcrResult recognize(BufferedImage image) {
        if (!properties.ocr().enabled()) {
            return new OcrResult("", 0.0, properties.ocr().languages(), false, "OCR is disabled");
        }
        try {
            ITesseract tesseract = new Tesseract();
            tesseract.setDatapath(properties.ocr().dataPath());
            tesseract.setLanguage(properties.ocr().languages());
            String text = tesseract.doOCR(image);
            double confidence = averageWordConfidence(tesseract, image);
            return new OcrResult(text == null ? "" : text, confidence, properties.ocr().languages(), true, null);
        } catch (TesseractException exception) {
            return new OcrResult("", 0.0, properties.ocr().languages(), false, exception.getMessage());
        }
    }

    private double averageWordConfidence(ITesseract tesseract, BufferedImage image) {
        List<Word> words = tesseract.getWords(image, ITessAPI.TessPageIteratorLevel.RIL_WORD);
        if (words == null || words.isEmpty()) {
            return 0.0;
        }
        return words.stream()
                .mapToDouble(Word::getConfidence)
                .average()
                .orElse(0.0);
    }
}
