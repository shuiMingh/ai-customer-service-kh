package com.example.aicustomerservice.document.vision;

import java.awt.image.BufferedImage;

public interface ImageUnderstandingService {

    ImageUnderstandingResult analyze(BufferedImage image, String question);
}
