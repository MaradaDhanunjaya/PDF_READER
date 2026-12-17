package com.studynotes;

import java.nio.file.Path;

/**
 * Holds metadata and extracted text for an uploaded PDF document.
 */
public class PDFInfo {
    private final Path filePath;
    private final String fileName;
    private final long fileSizeBytes;
    private final int pageCount;
    private final String extractedText;
    private final int characterCount;
    private final int wordCount;

    public PDFInfo(Path filePath, long fileSizeBytes, int pageCount, String extractedText) {
        this.filePath = filePath;
        this.fileName = filePath.getFileName().toString();
        this.fileSizeBytes = fileSizeBytes;
        this.pageCount = pageCount;
        this.extractedText = extractedText == null ? "" : extractedText;
        this.characterCount = this.extractedText.length();
        this.wordCount = countWords(this.extractedText);
    }

    private int countWords(String text) {
        if (text.isBlank()) {
            return 0;
        }
        return text.trim().split("\\s+").length;
    }

    public Path getFilePath() {
        return filePath;
    }

    public String getFileName() {
        return fileName;
    }

    public long getFileSizeBytes() {
        return fileSizeBytes;
    }

    public int getPageCount() {
        return pageCount;
    }

    public String getExtractedText() {
        return extractedText;
    }

    public int getCharacterCount() {
        return characterCount;
    }

    public int getWordCount() {
        return wordCount;
    }

    /**
     * Returns a human-readable file size string (B, KB, or MB).
     */
    public String getFormattedFileSize() {
        if (fileSizeBytes < 1024) {
            return fileSizeBytes + " B";
        }
        double kb = fileSizeBytes / 1024.0;
        if (kb < 1024.0) {
            return String.format("%.2f KB", kb);
        }
        return String.format("%.2f MB", kb / 1024.0);
    }
}
