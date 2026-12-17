package com.studynotes;

import java.util.Scanner;

/**
 * Application entry point for the console-based PDF-to-Study-Notes Generator.
 */
public class Main {

    public static void main(String[] args) {
        AIConfig aiConfig = AIService.resolveConfigWithLocalFallback(AIConfig.fromEnvironment());
        PDFService pdfService = new PDFService();
        AIService aiService = new AIService(aiConfig);
        SummaryService summaryService = new SummaryService(aiService);
        FlashcardService flashcardService = new FlashcardService(aiService);
        QuestionService questionService = new QuestionService(aiService);
        FileService fileService = new FileService();

        try (Scanner scanner = new Scanner(System.in)) {
            ConsoleMenu menu = new ConsoleMenu(
                    scanner,
                    pdfService,
                    aiService,
                    summaryService,
                    flashcardService,
                    questionService,
                    fileService
            );
            menu.start();
        }
    }
}
