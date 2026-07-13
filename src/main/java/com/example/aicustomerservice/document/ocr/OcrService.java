package com.example.aicustomerservice.document.ocr;

import java.awt.image.BufferedImage;

public interface OcrService {

    OcrResult recognize(BufferedImage image);
}
