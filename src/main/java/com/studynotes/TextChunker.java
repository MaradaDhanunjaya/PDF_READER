package com.studynotes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Utility for splitting large extracted PDF text into manageable chunks
 * and selecting relevant chunks for question answering.
 */
public final class TextChunker {

    public static final int DEFAULT_CHUNK_SIZE = 24000;
    public static final int DEFAULT_OVERLAP = 500;

    private TextChunker() {
    }

    public static List<String> splitIntoChunks(String text) {
        return splitIntoChunks(text, DEFAULT_CHUNK_SIZE, DEFAULT_OVERLAP);
    }

    /**
     * Splits text into chunks up to {@code maxChunkSize} characters, preferring
     * paragraph or newline boundaries so sentences are not cut abruptly.
     */
    public static List<String> splitIntoChunks(String text, int maxChunkSize, int overlap) {
        List<String> chunks = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return chunks;
        }

        String normalized = text.trim();
        if (normalized.length() <= maxChunkSize) {
            chunks.add(normalized);
            return chunks;
        }

        int safeOverlap = Math.max(0, Math.min(overlap, maxChunkSize / 4));
        int start = 0;
        int length = normalized.length();

        while (start < length) {
            int hardEnd = Math.min(start + maxChunkSize, length);
            int end = hardEnd;

            if (hardEnd < length) {
                int splitPoint = findNaturalBreak(normalized, start, hardEnd);
                if (splitPoint > start + (maxChunkSize / 2)) {
                    end = splitPoint;
                }
            }

            String chunk = normalized.substring(start, end).trim();
            if (!chunk.isEmpty()) {
                chunks.add(chunk);
            }

            if (end >= length) {
                break;
            }

            int nextStart = end - safeOverlap;
            if (nextStart <= start) {
                nextStart = end;
            }
            start = nextStart;
        }

        return chunks;
    }

    /**
     * Ranks chunks by keyword overlap with the user's question and returns up to {@code maxChunks}.
     * Used when a document is very large so Q&A focuses on the most relevant sections first.
     */
    public static List<String> selectRelevantChunks(List<String> chunks, String question, int maxChunks) {
        if (chunks.size() <= maxChunks) {
            return new ArrayList<>(chunks);
        }

        Set<String> keywords = extractKeywords(question);
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            indices.add(i);
        }

        indices.sort(Comparator.comparingInt((Integer idx) -> scoreChunk(chunks.get(idx), keywords)).reversed());

        List<Integer> chosen = new ArrayList<>(indices.subList(0, maxChunks));
        chosen.sort(Integer::compareTo); // Restore document order

        List<String> result = new ArrayList<>();
        for (int idx : chosen) {
            result.add(chunks.get(idx));
        }
        return result;
    }

    private static int findNaturalBreak(String text, int start, int hardEnd) {
        int paragraphBreak = text.lastIndexOf("\n\n", hardEnd);
        if (paragraphBreak > start) {
            return paragraphBreak;
        }
        int lineBreak = text.lastIndexOf('\n', hardEnd);
        if (lineBreak > start) {
            return lineBreak;
        }
        int sentenceBreak = text.lastIndexOf(". ", hardEnd);
        if (sentenceBreak > start) {
            return sentenceBreak + 1;
        }
        int spaceBreak = text.lastIndexOf(' ', hardEnd);
        if (spaceBreak > start) {
            return spaceBreak;
        }
        return hardEnd;
    }

    private static Set<String> extractKeywords(String question) {
        Set<String> keywords = new HashSet<>();
        if (question == null) {
            return keywords;
        }
        String[] tokens = question.toLowerCase(Locale.ROOT).split("[^a-z0-9]+");
        for (String token : tokens) {
            if (token.length() >= 3) {
                keywords.add(token);
            }
        }
        return keywords;
    }

    private static int scoreChunk(String chunk, Set<String> keywords) {
        if (keywords.isEmpty()) {
            return 0;
        }
        String lower = chunk.toLowerCase(Locale.ROOT);
        int score = 0;
        for (String keyword : keywords) {
            if (lower.contains(keyword)) {
                score++;
            }
        }
        return score;
    }
}
