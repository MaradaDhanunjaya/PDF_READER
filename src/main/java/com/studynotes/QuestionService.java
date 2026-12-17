package com.studynotes;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Generates practice questions (short-answer + multiple-choice with answers)
 * and answers student questions strictly from the uploaded PDF content.
 */
public class QuestionService {

    public static final String NOT_AVAILABLE_MESSAGE =
            "Sorry, the answer is not available in the uploaded document.";

    private static final int MAX_QA_CHUNKS = 4;

    private static final String PRACTICE_SYSTEM_PROMPT =
            "You are an experienced educator creating practice exam questions strictly from a PDF document. "
                    + "All questions, options, and answers must be grounded in the provided text only.";

    private static final String QA_SYSTEM_PROMPT =
            "You are a strict document-grounded question-answering assistant. "
                    + "Answer the user's question using ONLY the provided PDF document text. "
                    + "Do NOT use outside knowledge, assumptions, or guessing. "
                    + "If the answer is not explicitly present or directly supported in the provided text, "
                    + "respond ONLY with the exact sentence:\n"
                    + NOT_AVAILABLE_MESSAGE;

    private final AIService aiService;

    public QuestionService(AIService aiService) {
        this.aiService = aiService;
    }

    public String generatePracticeQuestions(String pdfText) throws StudyNotesException {
        return generatePracticeQuestions(pdfText, message -> {});
    }

    /**
     * Generates 5 short-answer questions, 5 multiple-choice questions (A-D),
     * and the correct answers for the multiple-choice questions.
     */
    public String generatePracticeQuestions(String pdfText, Consumer<String> progressCallback)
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
                    PRACTICE_SYSTEM_PROMPT,
                    (index, total, chunkText) -> "Summarize the key concepts, facts, and testable points from section "
                            + (index + 1) + " of " + total + " strictly based on the text.\n\n"
                            + "SECTION TEXT:\n" + chunkText,
                    progressCallback);
            StringBuilder condensed = new StringBuilder();
            for (int i = 0; i < partialExtracts.size(); i++) {
                condensed.append("--- Section ").append(i + 1).append(" ---\n")
                        .append(partialExtracts.get(i)).append("\n\n");
            }
            sourceText = condensed.toString();
        }

        progressCallback.accept("Generating 5 short-answer and 5 multiple-choice questions...");
        String prompt = "Based strictly on the document material below, generate practice questions in this exact structure:\n\n"
                + "PART 1: SHORT-ANSWER QUESTIONS (5 Questions)\n"
                + "1. <question>\n"
                + "   Sample Answer: <brief answer from document>\n"
                + "(Repeat for questions 1 to 5)\n\n"
                + "PART 2: MULTIPLE-CHOICE QUESTIONS (5 Questions)\n"
                + "1. <question>\n"
                + "   A) <option A>\n"
                + "   B) <option B>\n"
                + "   C) <option C>\n"
                + "   D) <option D>\n"
                + "(Repeat for questions 1 to 5)\n\n"
                + "PART 3: MULTIPLE-CHOICE ANSWER KEY\n"
                + "1. <Correct Letter> - <brief explanation from the document>\n"
                + "(Repeat for 1 to 5)\n\n"
                + "Ensure every question and answer comes strictly from the document.\n\n"
                + "DOCUMENT MATERIAL:\n" + sourceText;

        return aiService.generateContent(PRACTICE_SYSTEM_PROMPT, prompt);
    }

    /**
     * Answers a user question using only the extracted PDF text.
     * Returns {@link #NOT_AVAILABLE_MESSAGE} when the answer is not found in the PDF.
     */
    public String answerQuestion(String pdfText, String question) throws StudyNotesException {
        if (pdfText == null || pdfText.isBlank()) {
            throw new StudyNotesException("No extracted PDF text is available.");
        }
        if (question == null || question.isBlank()) {
            throw new StudyNotesException("Please enter a valid question.");
        }

        List<String> chunks = TextChunker.splitIntoChunks(pdfText);
        if (chunks.size() == 1) {
            String answer = queryChunk(chunks.get(0), question);
            return normalizeAnswer(answer);
        }

        List<String> relevantChunks = TextChunker.selectRelevantChunks(chunks, question, MAX_QA_CHUNKS);
        List<String> rawAnswers = aiService.generateForChunks(
                relevantChunks,
                QA_SYSTEM_PROMPT,
                (index, total, chunkText) -> buildQaPrompt(chunkText, question),
                msg -> {});

        List<String> foundAnswers = new ArrayList<>();
        for (String raw : rawAnswers) {
            String candidate = normalizeAnswer(raw);
            if (!NOT_AVAILABLE_MESSAGE.equals(candidate)) {
                foundAnswers.add(candidate);
            }
        }

        if (foundAnswers.isEmpty()) {
            return NOT_AVAILABLE_MESSAGE;
        }
        if (foundAnswers.size() == 1) {
            return foundAnswers.get(0);
        }

        String combinePrompt = "Combine the following partial answers (all taken strictly from the same PDF) "
                + "into one clear, concise answer to the student's question. "
                + "Do not add any information not found in these partial answers.\n\n"
                + "QUESTION: " + question + "\n\n"
                + "PARTIAL ANSWERS:\n" + String.join("\n---\n", foundAnswers);
        return normalizeAnswer(aiService.generateContent(QA_SYSTEM_PROMPT, combinePrompt));
    }

    private String queryChunk(String chunkText, String question) throws StudyNotesException {
        return aiService.generateContent(QA_SYSTEM_PROMPT, buildQaPrompt(chunkText, question));
    }

    private String buildQaPrompt(String chunkText, String question) {
        return "PDF DOCUMENT CONTENT:\n" + chunkText + "\n\n"
                + "STUDENT QUESTION:\n" + question.trim() + "\n\n"
                + "Remember: If the answer is not in the PDF document content above, respond ONLY with:\n"
                + NOT_AVAILABLE_MESSAGE;
    }

    private String normalizeAnswer(String rawAnswer) {
        if (rawAnswer == null || rawAnswer.isBlank()) {
            return NOT_AVAILABLE_MESSAGE;
        }
        String trimmed = rawAnswer.trim();
        String lower = trimmed.toLowerCase();
        if (lower.contains("not available in the uploaded document")
                || lower.equals("sorry, the answer is not available in the uploaded document")) {
            return NOT_AVAILABLE_MESSAGE;
        }
        return trimmed;
    }
}
