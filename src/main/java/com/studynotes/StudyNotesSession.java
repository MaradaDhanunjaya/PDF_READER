package com.studynotes;

import java.util.Collections;
import java.util.List;

/**
 * Stores the active uploaded PDF and all generated study notes for the current session.
 */
public class StudyNotesSession {

    private PDFInfo currentPdf;
    private String summary;
    private String importantPoints;
    private String definitions;
    private List<Flashcard> flashcards;
    private String practiceQuestions;

    public void setCurrentPdf(PDFInfo currentPdf) {
        this.currentPdf = currentPdf;
        // Clear previous study notes whenever a new PDF is uploaded
        this.summary = null;
        this.importantPoints = null;
        this.definitions = null;
        this.flashcards = null;
        this.practiceQuestions = null;
    }

    public PDFInfo getCurrentPdf() {
        return currentPdf;
    }

    public boolean hasPdf() {
        return currentPdf != null;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getImportantPoints() {
        return importantPoints;
    }

    public void setImportantPoints(String importantPoints) {
        this.importantPoints = importantPoints;
    }

    public String getDefinitions() {
        return definitions;
    }

    public void setDefinitions(String definitions) {
        this.definitions = definitions;
    }

    public List<Flashcard> getFlashcards() {
        return flashcards == null ? Collections.emptyList() : Collections.unmodifiableList(flashcards);
    }

    public void setFlashcards(List<Flashcard> flashcards) {
        this.flashcards = flashcards;
    }

    public boolean hasFlashcards() {
        return flashcards != null && !flashcards.isEmpty();
    }

    public String getPracticeQuestions() {
        return practiceQuestions;
    }

    public void setPracticeQuestions(String practiceQuestions) {
        this.practiceQuestions = practiceQuestions;
    }

    public boolean hasAnyGeneratedNotes() {
        return isNotBlank(summary)
                || isNotBlank(importantPoints)
                || isNotBlank(definitions)
                || hasFlashcards()
                || isNotBlank(practiceQuestions);
    }

    private boolean isNotBlank(String value) {
        return value != null && !value.isBlank();
    }
}
