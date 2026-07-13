package com.example.aicustomerservice.document.vision;

import org.springframework.stereotype.Service;

import java.awt.image.BufferedImage;

@Service
public class UnsupportedImageUnderstandingService implements ImageUnderstandingService {

    @Override
    public ImageUnderstandingResult analyze(BufferedImage image, String question) {
        return new ImageUnderstandingResult(false, "", "Current version only supports OCR text extraction; vision understanding is reserved.");
    }
}
