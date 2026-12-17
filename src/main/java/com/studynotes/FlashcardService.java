package com.studynotes;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Generates study flashcards (Question + Answer) strictly from extracted PDF content.
 */
public class FlashcardService {

    private static final String SYSTEM_PROMPT =
            "You are an educational study assistant creating flashcards for a student. "
                    + "Every flashcard must be based STRICTLY on the provided PDF text. "
                    + "Never include facts or answers that are not in the document.";

    private static final Pattern QUESTION_LINE =
            Pattern.compile("^(?:\\*\\*)?(?:Q|Question)\\s*(?:\\d+)?\\s*:(?:\\*\\*)?\\s*(.*)$",
                    Pattern.CASE_INSENSITIVE);
    private static final Pattern ANSWER_LINE =
            Pattern.compile("^(?:\\*\\*)?(?:A|Answer)\\s*(?:\\d+)?\\s*:(?:\\*\\*)?\\s*(.*)$",
                    Pattern.CASE_INSENSITIVE);

    private final AIService aiService;

    public FlashcardService(AIService aiService) {
        this.aiService = aiService;
    }

    public List<Flashcard> generateFlashcards(String pdfText) throws StudyNotesException {
        return generateFlashcards(pdfText, message -> {});
    }

    /**
     * Generates a list of study flashcards from the PDF text.
     * Splits large PDFs into chunks before combining into a final flashcard deck.
     */
    public List<Flashcard> generateFlashcards(String pdfText, Consumer<String> progressCallback)
            throws StudyNotesException {
        if (pdfText == null || pdfText.isBlank()) {
            throw new StudyNotesException("No extracted PDF text is available.");
        }

        List<String> chunks = TextChunker.splitIntoChunks(pdfText);
        String sourceText;

        if (chunks.size() == 1) {
            sourceText = chunks.get(0);
        } else {
            List<String> partialExtracts = aiService.generateForChunks(
                    chunks,
                    SYSTEM_PROMPT,
                    (index, total, chunkText) -> "Extract 4 to 6 key testable facts/concepts (with brief explanations) "
                            + "from section " + (index + 1) + " of " + total + " strictly based on the text.\n\n"
                            + "SECTION TEXT:\n" + chunkText,
                    progressCallback);
            StringBuilder condensed = new StringBuilder();
            for (int i = 0; i < partialExtracts.size(); i++) {
                condensed.append("--- Section ").append(i + 1).append(" ---\n")
                        .append(partialExtracts.get(i)).append("\n\n");
            }
            sourceText = condensed.toString();
        }

        progressCallback.accept("Generating flashcards...");
        String prompt = "Create 8 to 10 clear study flashcards based strictly on the material below.\n"
                + "Follow this EXACT format for every flashcard (no extra commentary):\n\n"
                + "Q: <concise question>\n"
                + "A: <clear, simple answer from the document>\n"
                + "---\n\n"
                + "DOCUMENT MATERIAL:\n" + sourceText;

        String rawResponse = aiService.generateContent(SYSTEM_PROMPT, prompt);
        List<Flashcard> cards = parseFlashcards(rawResponse);

        if (cards.isEmpty()) {
            throw new StudyNotesException(
                    "Could not parse flashcards from the AI response. Please try generating again.");
        }
        return cards;
    }

    /**
     * Parses Q:/A: blocks from AI output into {@link Flashcard} objects.
     */
    List<Flashcard> parseFlashcards(String rawResponse) {
        List<Flashcard> cards = new ArrayList<>();
        if (rawResponse == null || rawResponse.isBlank()) {
            return cards;
        }

        String currentQuestion = null;
        StringBuilder currentAnswer = new StringBuilder();
        boolean readingAnswer = false;

        String[] lines = rawResponse.replace("\r\n", "\n").split("\n");
        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.equals("---")) {
                if (currentQuestion != null && readingAnswer && !currentAnswer.toString().isBlank()) {
                    cards.add(new Flashcard(currentQuestion, currentAnswer.toString()));
                    currentQuestion = null;
                    currentAnswer.setLength(0);
                    readingAnswer = false;
                }
                continue;
            }

            Matcher qMatcher = QUESTION_LINE.matcher(line);
            if (qMatcher.matches()) {
                if (currentQuestion != null && !currentAnswer.toString().isBlank()) {
                    cards.add(new Flashcard(currentQuestion, currentAnswer.toString()));
                }
                currentQuestion = qMatcher.group(1).trim();
                currentAnswer.setLength(0);
                readingAnswer = false;
                continue;
            }

            Matcher aMatcher = ANSWER_LINE.matcher(line);
            if (aMatcher.matches() && currentQuestion != null) {
                readingAnswer = true;
                String initialAnswer = aMatcher.group(1).trim();
                if (!initialAnswer.isEmpty()) {
                    currentAnswer.append(initialAnswer);
                }
                continue;
            }

            if (currentQuestion != null) {
                if (readingAnswer) {
                    if (currentAnswer.length() > 0) {
                        currentAnswer.append(' ');
                    }
                    currentAnswer.append(line);
                } else {
                    currentQuestion = (currentQuestion + " " + line).trim();
                }
            }
        }

        if (currentQuestion != null && !currentAnswer.toString().isBlank()) {
            cards.add(new Flashcard(currentQuestion, currentAnswer.toString()));
        }

        return cards;
    }

    /**
     * Formats flashcards into a clean printable / saveable string.
     */
    public String formatFlashcards(List<Flashcard> flashcards) {
        if (flashcards == null || flashcards.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < flashcards.size(); i++) {
            Flashcard card = flashcards.get(i);
            sb.append("Flashcard ").append(i + 1).append(":\n")
                    .append("  Q: ").append(card.getQuestion()).append("\n")
                    .append("  A: ").append(card.getAnswer()).append("\n");
            if (i < flashcards.size() - 1) {
                sb.append("\n");
            }
        }
        return sb.toString();
    }
}
