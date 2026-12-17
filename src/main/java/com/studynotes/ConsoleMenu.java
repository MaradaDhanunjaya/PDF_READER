package com.studynotes;

import java.nio.file.Path;
import java.util.List;
import java.util.Scanner;

/**
 * Provides the interactive 100% console-based user interface for the
 * PDF-to-Study-Notes Generator.
 */
public class ConsoleMenu {

    private final Scanner scanner;
    private final PDFService pdfService;
    private final AIService aiService;
    private final SummaryService summaryService;
    private final FlashcardService flashcardService;
    private final QuestionService questionService;
    private final FileService fileService;
    private final StudyNotesSession session;

    public ConsoleMenu(
            Scanner scanner,
            PDFService pdfService,
            AIService aiService,
            SummaryService summaryService,
            FlashcardService flashcardService,
            QuestionService questionService,
            FileService fileService) {
        this.scanner = scanner;
        this.pdfService = pdfService;
        this.aiService = aiService;
        this.summaryService = summaryService;
        this.flashcardService = flashcardService;
        this.questionService = questionService;
        this.fileService = fileService;
        this.session = new StudyNotesSession();
    }

    /**
     * Runs the main console loop until the user chooses Exit (10) or input ends.
     */
    public void start() {
        printStartupBanner();

        boolean running = true;
        while (running) {
            printMainMenu();
            String choice = readLine();
            if (choice == null) {
                System.out.println("\nInput stream closed. Exiting PDF-to-Study-Notes Generator.");
                break;
            }

            switch (choice.trim()) {
                case "1" -> handleUploadPdf();
                case "2" -> handleGenerateSummary();
                case "3" -> handleGenerateImportantPoints();
                case "4" -> handleGenerateDefinitions();
                case "5" -> handleGenerateFlashcards();
                case "6" -> handleGeneratePracticeQuestions();
                case "7" -> handleAskQuestions();
                case "8" -> handleSaveStudyNotes();
                case "9" -> handleViewPdfInfo();
                case "10" -> {
                    System.out.println("\nThank you for using PDF-to-Study-Notes Generator. Happy studying!");
                    running = false;
                }
                default -> System.out.println(
                        "\n[Error] Invalid choice '" + choice.trim() + "'. Please enter a number between 1 and 10.");
            }
        }
    }

    private void printStartupBanner() {
        AIConfig config = aiService.getConfig();
        System.out.println();
        System.out.println("========================================");
        System.out.println("     PDF-TO-STUDY-NOTES GENERATOR");
        System.out.println("========================================");
        System.out.println("AI Provider : " + config.getProvider());
        System.out.println("AI Model    : " + config.getModel());
        String authStatus;
        if (!config.requiresApiKey()) {
            authStatus = "Not required (local Ollama)";
        } else if (config.hasApiKey()) {
            authStatus = "Configured";
        } else {
            authStatus = "NOT CONFIGURED (set GEMINI_API_KEY, AI_API_KEY, or run Ollama locally)";
        }
        System.out.println("API Key     : " + authStatus);
        System.out.println("Notice      : Avoid uploading confidential/personal PDFs and always");
        System.out.println("              verify AI-generated notes against your original PDF.");
    }

    private void printMainMenu() {
        System.out.println();
        System.out.println("========================================");
        System.out.println("       PDF-TO-STUDY-NOTES GENERATOR");
        System.out.println("========================================");
        if (session.hasPdf()) {
            PDFInfo pdf = session.getCurrentPdf();
            System.out.println("Active PDF: " + pdf.getFileName() + " (" + pdf.getPageCount() + " page(s))");
        } else {
            System.out.println("Active PDF: None uploaded yet");
        }
        System.out.println();
        System.out.println("1. Upload PDF");
        System.out.println("2. Generate Summary");
        System.out.println("3. Generate Important Points");
        System.out.println("4. Generate Definitions");
        System.out.println("5. Generate Flashcards");
        System.out.println("6. Generate Practice Questions");
        System.out.println("7. Ask Questions About PDF");
        System.out.println("8. Save Study Notes");
        System.out.println("9. View Uploaded PDF Information");
        System.out.println("10. Exit");
        System.out.println();
        System.out.print("Enter your choice: ");
    }

    private void handleUploadPdf() {
        System.out.print("\nEnter the complete PDF file path: ");
        String pathInput = readLine();
        if (pathInput == null) {
            return;
        }

        try {
            PDFInfo pdfInfo = pdfService.loadAndExtract(pathInput);
            session.setCurrentPdf(pdfInfo);

            System.out.println("\n[Success] PDF loaded and text extracted!");
            System.out.println("File Name   : " + pdfInfo.getFileName());
            System.out.println("Total Pages : " + pdfInfo.getPageCount());
            System.out.println("File Size   : " + pdfInfo.getFormattedFileSize());
            System.out.println("Word Count  : " + pdfInfo.getWordCount());
            System.out.println("Characters  : " + pdfInfo.getCharacterCount());
            System.out.println("Reminder    : AI-generated study notes should be checked against the original PDF.");
        } catch (StudyNotesException e) {
            System.out.println("\n[PDF Error] " + e.getMessage());
        }
    }

    private void handleGenerateSummary() {
        if (!ensurePdfLoaded() || !ensureAiConfigured()) {
            return;
        }
        try {
            System.out.println();
            String summary = summaryService.generateSummary(
                    session.getCurrentPdf().getExtractedText(),
                    System.out::println);
            session.setSummary(summary);
            printSection("PDF SUMMARY", summary);
        } catch (StudyNotesException e) {
            System.out.println("\n[AI Error] " + e.getMessage());
        }
    }

    private void handleGenerateImportantPoints() {
        if (!ensurePdfLoaded() || !ensureAiConfigured()) {
            return;
        }
        try {
            System.out.println();
            String points = summaryService.generateImportantPoints(
                    session.getCurrentPdf().getExtractedText(),
                    System.out::println);
            session.setImportantPoints(points);
            printSection("IMPORTANT POINTS", points);
        } catch (StudyNotesException e) {
            System.out.println("\n[AI Error] " + e.getMessage());
        }
    }

    private void handleGenerateDefinitions() {
        if (!ensurePdfLoaded() || !ensureAiConfigured()) {
            return;
        }
        try {
            System.out.println();
            String definitions = summaryService.generateDefinitions(
                    session.getCurrentPdf().getExtractedText(),
                    System.out::println);
            session.setDefinitions(definitions);
            printSection("KEY DEFINITIONS", definitions);
        } catch (StudyNotesException e) {
            System.out.println("\n[AI Error] " + e.getMessage());
        }
    }

    private void handleGenerateFlashcards() {
        if (!ensurePdfLoaded() || !ensureAiConfigured()) {
            return;
        }
        try {
            System.out.println();
            List<Flashcard> cards = flashcardService.generateFlashcards(
                    session.getCurrentPdf().getExtractedText(),
                    System.out::println);
            session.setFlashcards(cards);
            displayFlashcardsOneByOne(cards);
        } catch (StudyNotesException e) {
            System.out.println("\n[AI Error] " + e.getMessage());
        }
    }

    private void displayFlashcardsOneByOne(List<Flashcard> cards) {
        System.out.println("\n========================================");
        System.out.println("   STUDY FLASHCARDS (" + cards.size() + " cards)");
        System.out.println("========================================");

        boolean showAll = false;
        for (int i = 0; i < cards.size(); i++) {
            Flashcard card = cards.get(i);
            System.out.println("\n--- Flashcard " + (i + 1) + " of " + cards.size() + " ---");
            System.out.println("Question: " + card.getQuestion());

            if (!showAll) {
                System.out.print("Press Enter to reveal answer (or type 'all' / 'q' to quit): ");
                String input = readLine();
                if (input == null || input.trim().equalsIgnoreCase("q")) {
                    System.out.println("Returning to main menu. All " + cards.size()
                            + " flashcards remain saved in your session.");
                    return;
                }
                if (input.trim().equalsIgnoreCase("all")) {
                    showAll = true;
                }
            }

            System.out.println("Answer  : " + card.getAnswer());

            if (!showAll && i < cards.size() - 1) {
                System.out.print("Press Enter for next flashcard (or type 'q' to return to menu): ");
                String next = readLine();
                if (next == null || next.trim().equalsIgnoreCase("q")) {
                    return;
                }
            }
        }
        System.out.println("\n[End of flashcard deck]");
    }

    private void handleGeneratePracticeQuestions() {
        if (!ensurePdfLoaded() || !ensureAiConfigured()) {
            return;
        }
        try {
            System.out.println();
            String questions = questionService.generatePracticeQuestions(
                    session.getCurrentPdf().getExtractedText(),
                    System.out::println);
            session.setPracticeQuestions(questions);
            printSection("PRACTICE QUESTIONS", questions);
        } catch (StudyNotesException e) {
            System.out.println("\n[AI Error] " + e.getMessage());
        }
    }

    private void handleAskQuestions() {
        if (!ensurePdfLoaded() || !ensureAiConfigured()) {
            return;
        }
        System.out.println("\n========================================");
        System.out.println("       ASK QUESTIONS ABOUT THE PDF");
        System.out.println("========================================");
        System.out.println("Answers are strictly based on: " + session.getCurrentPdf().getFileName());
        System.out.println("Type 'back' to return to the main menu.");

        while (true) {
            System.out.print("\nYour question: ");
            String question = readLine();
            if (question == null || question.trim().equalsIgnoreCase("back")
                    || question.trim().equalsIgnoreCase("exit")) {
                break;
            }
            if (question.isBlank()) {
                System.out.println("Please enter a question or type 'back' to return.");
                continue;
            }

            try {
                System.out.println("Searching document for answer...");
                String answer = questionService.answerQuestion(
                        session.getCurrentPdf().getExtractedText(), question);
                System.out.println("\nAnswer:\n" + answer);
            } catch (StudyNotesException e) {
                System.out.println("\n[AI Error] " + e.getMessage());
            }
        }
    }

    private void handleSaveStudyNotes() {
        if (!ensurePdfLoaded()) {
            return;
        }
        if (!session.hasAnyGeneratedNotes()) {
            System.out.println("\n[Info] You have not generated any study notes yet. "
                    + "Please generate at least one section (Options 2-6) before saving.");
            return;
        }

        System.out.println("\n--- Save Study Notes ---");
        System.out.println("1. All Generated Notes");
        System.out.println("2. Summary " + statusTag(session.getSummary() != null));
        System.out.println("3. Important Points " + statusTag(session.getImportantPoints() != null));
        System.out.println("4. Definitions " + statusTag(session.getDefinitions() != null));
        System.out.println("5. Flashcards " + statusTag(session.hasFlashcards()));
        System.out.println("6. Practice Questions " + statusTag(session.getPracticeQuestions() != null));
        System.out.println("7. Cancel");
        System.out.print("Select what to save (1-7): ");

        String sectionChoice = readLine();
        if (sectionChoice == null) {
            return;
        }

        FileService.NoteSection section;
        switch (sectionChoice.trim()) {
            case "1" -> section = FileService.NoteSection.ALL;
            case "2" -> section = FileService.NoteSection.SUMMARY;
            case "3" -> section = FileService.NoteSection.IMPORTANT_POINTS;
            case "4" -> section = FileService.NoteSection.DEFINITIONS;
            case "5" -> section = FileService.NoteSection.FLASHCARDS;
            case "6" -> section = FileService.NoteSection.PRACTICE_QUESTIONS;
            case "7" -> {
                System.out.println("Save cancelled.");
                return;
            }
            default -> {
                System.out.println("[Error] Invalid save option.");
                return;
            }
        }

        System.out.print("Choose file format (1 = Markdown .md, 2 = Plain Text .txt): ");
        String formatChoice = readLine();
        if (formatChoice == null) {
            return;
        }

        FileService.ExportFormat format;
        switch (formatChoice.trim()) {
            case "1", "md", ".md" -> format = FileService.ExportFormat.MARKDOWN;
            case "2", "txt", ".txt" -> format = FileService.ExportFormat.TEXT;
            default -> {
                System.out.println("[Error] Invalid format selection. Please choose 1 (.md) or 2 (.txt).");
                return;
            }
        }

        System.out.print("Enter output filename (or press Enter for default): ");
        String customName = readLine();
        if (customName == null) {
            return;
        }

        try {
            Path savedPath = fileService.saveNotes(session, section, format, customName);
            System.out.println("\n[Success] Study notes saved to:\n" + savedPath);
        } catch (StudyNotesException e) {
            System.out.println("\n[Save Error] " + e.getMessage());
        }
    }

    private void handleViewPdfInfo() {
        if (!ensurePdfLoaded()) {
            return;
        }
        PDFInfo pdf = session.getCurrentPdf();
        System.out.println("\n========================================");
        System.out.println("       UPLOADED PDF INFORMATION");
        System.out.println("========================================");
        System.out.println("File Name         : " + pdf.getFileName());
        System.out.println("Full Path         : " + pdf.getFilePath());
        System.out.println("File Size         : " + pdf.getFormattedFileSize());
        System.out.println("Total Pages       : " + pdf.getPageCount());
        System.out.println("Word Count        : " + pdf.getWordCount());
        System.out.println("Character Count   : " + pdf.getCharacterCount());
        System.out.println();
        System.out.println("Generated Notes Status:");
        System.out.println("  Summary           : " + statusTag(session.getSummary() != null));
        System.out.println("  Important Points  : " + statusTag(session.getImportantPoints() != null));
        System.out.println("  Definitions       : " + statusTag(session.getDefinitions() != null));
        System.out.println("  Flashcards        : " + (session.hasFlashcards()
                ? "[Ready - " + session.getFlashcards().size() + " cards]"
                : "[Not generated]"));
        System.out.println("  Practice Questions: " + statusTag(session.getPracticeQuestions() != null));
    }

    private boolean ensurePdfLoaded() {
        if (!session.hasPdf()) {
            System.out.println("\n[Notice] No PDF is currently uploaded. "
                    + "Please select Option 1 (Upload PDF) first.");
            return false;
        }
        return true;
    }

    private boolean ensureAiConfigured() {
        if (!aiService.isConfigured()) {
            System.out.println("\n[AI Error] " + aiService.getConfig().getSetupInstructions());
            return false;
        }
        return true;
    }

    private void printSection(String title, String content) {
        System.out.println("\n========================================");
        System.out.println("  " + title);
        System.out.println("========================================");
        System.out.println(content);
        System.out.println("----------------------------------------");
        System.out.println("Note: Please verify important points against the original PDF.");
    }

    private String statusTag(boolean ready) {
        return ready ? "[Ready]" : "[Not generated]";
    }

    private String readLine() {
        if (!scanner.hasNextLine()) {
            return null;
        }
        return scanner.nextLine();
    }
}
