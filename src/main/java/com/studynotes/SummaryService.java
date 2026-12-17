package com.studynotes;

import java.util.List;
import java.util.function.Consumer;

/**
 * Generates student-friendly summaries, organized important points,
 * and document-grounded definitions from extracted PDF text.
 */
public class SummaryService {

    private static final String GROUNDED_SYSTEM_PROMPT =
            "You are an expert academic tutor helping a student study from a PDF document. "
                    + "Use clear, simple English suitable for students. "
                    + "Base your output STRICTLY on the provided document text. "
                    + "Do NOT invent, assume, or add outside facts or definitions not supported by the text.";

    private final AIService aiService;

    public SummaryService(AIService aiService) {
        this.aiService = aiService;
    }

    public String generateSummary(String pdfText) throws StudyNotesException {
        return generateSummary(pdfText, message -> {});
    }

    /**
     * Generates a clear, simple-English summary of the PDF content.
     * Large documents are split into chunks and synthesized into a single cohesive summary.
     */
    public String generateSummary(String pdfText, Consumer<String> progressCallback) throws StudyNotesException {
        List<String> chunks = validateAndChunk(pdfText);

        if (chunks.size() == 1) {
            progressCallback.accept("Generating summary...");
            String prompt = "Summarize the following educational document in simple, clear English. "
                    + "Preserve all important concepts, arguments, and takeaways without adding outside information.\n\n"
                    + "Structure your response with:\n"
                    + "- Overview (1 short paragraph)\n"
                    + "- Main Ideas (clear bullet points)\n"
                    + "- Key Takeaway (1-2 sentences)\n\n"
                    + "DOCUMENT TEXT:\n" + chunks.get(0);
            return aiService.generateContent(GROUNDED_SYSTEM_PROMPT, prompt);
        }

        List<String> partialSummaries = aiService.generateForChunks(
                chunks,
                GROUNDED_SYSTEM_PROMPT,
                (index, total, chunkText) -> "Summarize section " + (index + 1) + " of " + total
                        + " from an educational PDF in simple English. Keep all important facts and concepts, "
                        + "and do not add outside information.\n\nSECTION TEXT:\n" + chunkText,
                progressCallback);

        progressCallback.accept("Combining section summaries into final summary...");
        String combinePrompt = "Combine the following section summaries from one PDF document into a single, "
                + "well-structured, simple-English study summary. Remove duplicates and keep only information "
                + "present in these sections.\n\n"
                + "Structure your response with:\n"
                + "- Overview\n"
                + "- Main Ideas\n"
                + "- Key Takeaway\n\n"
                + joinSections(partialSummaries);
        return aiService.generateContent(GROUNDED_SYSTEM_PROMPT, combinePrompt);
    }

    public String generateImportantPoints(String pdfText) throws StudyNotesException {
        return generateImportantPoints(pdfText, message -> {});
    }

    /**
     * Generates organized important points covering topics, key concepts,
     * definitions, main explanations, and important facts.
     */
    public String generateImportantPoints(String pdfText, Consumer<String> progressCallback) throws StudyNotesException {
        List<String> chunks = validateAndChunk(pdfText);

        String formatInstructions = "Organize the study notes strictly under these 5 headings:\n"
                + "1. Important Topics\n"
                + "2. Key Concepts\n"
                + "3. Important Definitions\n"
                + "4. Main Explanations\n"
                + "5. Important Facts\n\n"
                + "Use clear bullet points under each heading and stick strictly to the document text.";

        if (chunks.size() == 1) {
            progressCallback.accept("Generating important points...");
            String prompt = "Extract the most important study points from the document below.\n"
                    + formatInstructions + "\n\nDOCUMENT TEXT:\n" + chunks.get(0);
            return aiService.generateContent(GROUNDED_SYSTEM_PROMPT, prompt);
        }

        List<String> partialPoints = aiService.generateForChunks(
                chunks,
                GROUNDED_SYSTEM_PROMPT,
                (index, total, chunkText) -> "Extract key topics, concepts, definitions, explanations, and facts from "
                        + "section " + (index + 1) + " of " + total + " strictly using the text below.\n\n"
                        + "SECTION TEXT:\n" + chunkText,
                progressCallback);

        progressCallback.accept("Organizing important points across all sections...");
        String combinePrompt = "Combine and deduplicate the extracted study points below into one clean study guide.\n"
                + formatInstructions + "\n\nEXTRACTED SECTIONS:\n" + joinSections(partialPoints);
        return aiService.generateContent(GROUNDED_SYSTEM_PROMPT, combinePrompt);
    }

    public String generateDefinitions(String pdfText) throws StudyNotesException {
        return generateDefinitions(pdfText, message -> {});
    }

    /**
     * Generates a student-friendly glossary of key terms and definitions strictly from the PDF.
     */
    public String generateDefinitions(String pdfText, Consumer<String> progressCallback) throws StudyNotesException {
        List<String> chunks = validateAndChunk(pdfText);

        String instructions = "Extract all important terms and their definitions directly from the provided text. "
                + "Format each entry as:\n"
                + "- **Term**: Simple-English definition based strictly on the document.\n"
                + "Do not invent definitions for terms that are not explained in the document. "
                + "If the document contains no explicit definitions, state that clearly.";

        if (chunks.size() == 1) {
            progressCallback.accept("Generating definitions...");
            String prompt = instructions + "\n\nDOCUMENT TEXT:\n" + chunks.get(0);
            return aiService.generateContent(GROUNDED_SYSTEM_PROMPT, prompt);
        }

        List<String> partialDefinitions = aiService.generateForChunks(
                chunks,
                GROUNDED_SYSTEM_PROMPT,
                (index, total, chunkText) -> instructions + "\n\nSECTION " + (index + 1) + " TEXT:\n" + chunkText,
                progressCallback);

        progressCallback.accept("Merging definitions glossary...");
        String combinePrompt = "Merge and deduplicate the following term definitions into one clean alphabetical "
                + "glossary. Preserve only definitions supported by the extracted text.\n\n"
                + joinSections(partialDefinitions);
        return aiService.generateContent(GROUNDED_SYSTEM_PROMPT, combinePrompt);
    }

    private List<String> validateAndChunk(String pdfText) throws StudyNotesException {
        if (pdfText == null || pdfText.isBlank()) {
            throw new StudyNotesException("No extracted PDF text is available.");
        }
        return TextChunker.splitIntoChunks(pdfText);
    }

    private String joinSections(List<String> sections) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < sections.size(); i++) {
            sb.append("--- Section ").append(i + 1).append(" ---\n")
                    .append(sections.get(i)).append("\n\n");
        }
        return sb.toString();
    }
}
