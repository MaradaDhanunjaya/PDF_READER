package com.studynotes;

/**
 * Represents a single study flashcard containing a question and an answer.
 */
public class Flashcard {
    private final String question;
    private final String answer;

    public Flashcard(String question, String answer) {
        this.question = question == null ? "" : question.trim();
        this.answer = answer == null ? "" : answer.trim();
    }

    public String getQuestion() {
        return question;
    }

    public String getAnswer() {
        return answer;
    }

    @Override
    public String toString() {
        return "Q: " + question + "\nA: " + answer;
    }
}
