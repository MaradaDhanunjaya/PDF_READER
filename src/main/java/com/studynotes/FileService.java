package com.studynotes;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Formats and saves generated study notes into .txt or .md files inside an output directory.
 */
public class FileService {

    public enum ExportFormat {
        MARKDOWN(".md"),
        TEXT(".txt");

        private final String extension;

        ExportFormat(String extension) {
            this.extension = extension;
        }

        public String getExtension() {
            return extension;
        }
    }

    public enum NoteSection {
        ALL("all_notes"),
        SUMMARY("summary"),
        IMPORTANT_POINTS("important_points"),
        DEFINITIONS("definitions"),
        FLASHCARDS("flashcards"),
        PRACTICE_QUESTIONS("practice_questions");

        private final String suffix;

        NoteSection(String suffix) {
            this.suffix = suffix;
        }

        public String getSuffix() {
            return suffix;
        }
    }

    private static final DateTimeFormatter DISPLAY_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path outputDirectory;
    private final FlashcardService flashcardFormatter;

    public FileService() {
        this(Paths.get("output"));
    }

    public FileService(Path outputDirectory) {
        this.outputDirectory = outputDirectory.toAbsolutePath().normalize();
        this.flashcardFormatter = new FlashcardService(null);
    }

    public Path getOutputDirectory() {
        return outputDirectory;
    }

    /**
     * Saves the requested section(s) from the session into the output folder.
     *
     * @param session        active study notes session
     * @param section        which section (or ALL) to save
     * @param format         MARKDOWN (.md) or TEXT (.txt)
     * @param customFileName optional base filename (null/blank for automatic naming)
     * @return path to the written file
     * @throws StudyNotesException if nothing is available to save or writing fails
     */
    public Path saveNotes(
            StudyNotesSession session,
            NoteSection section,
            ExportFormat format,
            String customFileName) throws StudyNotesException {

        if (session == null || !session.hasPdf()) {
            throw new StudyNotesException("No PDF has been uploaded yet.");
        }

        String content = buildExportContent(session, section, format);
        if (content.isBlank()) {
            throw new StudyNotesException(
                    "The selected section has not been generated yet. Generate it first before saving.");
        }

        ensureOutputDirectory();

        String fileName = resolveFileName(session.getCurrentPdf(), section, format, customFileName);
        Path targetFile = outputDirectory.resolve(fileName).normalize();

        // Guard against path traversal outside outputDirectory
        if (!targetFile.startsWith(outputDirectory)) {
            throw new StudyNotesException("Invalid output filename.");
        }

        try {
            Files.writeString(targetFile, content, StandardCharsets.UTF_8);
            return targetFile;
        } catch (IOException e) {
            throw new StudyNotesException("Failed to save study notes to file: " + targetFile, e);
        }
    }

    String buildExportContent(StudyNotesSession session, NoteSection section, ExportFormat format)
            throws StudyNotesException {

        StringBuilder body = new StringBuilder();
        boolean isMarkdown = (format == ExportFormat.MARKDOWN);

        switch (section) {
            case SUMMARY -> appendSectionIfPresent(body, "Summary", session.getSummary(), isMarkdown, true);
            case IMPORTANT_POINTS ->
                    appendSectionIfPresent(body, "Important Points", session.getImportantPoints(), isMarkdown, true);
            case DEFINITIONS ->
                    appendSectionIfPresent(body, "Definitions", session.getDefinitions(), isMarkdown, true);
            case FLASHCARDS -> {
                if (!session.hasFlashcards()) {
                    throw new StudyNotesException("Flashcards have not been generated yet.");
                }
                appendSectionIfPresent(
                        body,
                        "Flashcards",
                        flashcardFormatter.formatFlashcards(session.getFlashcards()),
                        isMarkdown,
                        true);
            }
            case PRACTICE_QUESTIONS ->
                    appendSectionIfPresent(body, "Practice Questions", session.getPracticeQuestions(), isMarkdown, true);
            case ALL -> {
                if (!session.hasAnyGeneratedNotes()) {
                    throw new StudyNotesException("No study notes have been generated yet.");
                }
                appendSectionIfPresent(body, "Summary", session.getSummary(), isMarkdown, false);
                appendSectionIfPresent(body, "Important Points", session.getImportantPoints(), isMarkdown, false);
                appendSectionIfPresent(body, "Definitions", session.getDefinitions(), isMarkdown, false);
                if (session.hasFlashcards()) {
                    appendSectionIfPresent(
                            body,
                            "Flashcards",
                            flashcardFormatter.formatFlashcards(session.getFlashcards()),
                            isMarkdown,
                            false);
                }
                appendSectionIfPresent(body, "Practice Questions", session.getPracticeQuestions(), isMarkdown, false);
            }
        }

        if (body.length() == 0) {
            return "";
        }

        PDFInfo pdf = session.getCurrentPdf();
        StringBuilder doc = new StringBuilder();
        if (isMarkdown) {
            doc.append("# Study Notes: ").append(pdf.getFileName()).append("\n\n");
            doc.append("- **Source PDF:** ").append(pdf.getFileName()).append("\n");
            doc.append("- **Pages:** ").append(pdf.getPageCount()).append("\n");
            doc.append("- **Generated On:** ").append(LocalDateTime.now().format(DISPLAY_TIME)).append("\n\n");
            doc.append("---\n\n");
            doc.append(body);
            doc.append("---\n");
            doc.append("*Responsible AI Notice: These study notes were generated by AI from the uploaded PDF. "
                    + "Please verify key details against your original document.*\n");
        } else {
            doc.append("============================================================\n");
            doc.append("STUDY NOTES: ").append(pdf.getFileName()).append("\n");
            doc.append("Pages: ").append(pdf.getPageCount())
                    .append(" | Generated On: ").append(LocalDateTime.now().format(DISPLAY_TIME)).append("\n");
            doc.append("============================================================\n\n");
            doc.append(body);
            doc.append("------------------------------------------------------------\n");
            doc.append("Responsible AI Notice: These study notes were generated by AI from\n");
            doc.append("the uploaded PDF. Please verify key details against the original PDF.\n");
        }

        return doc.toString();
    }

    private void appendSectionIfPresent(
            StringBuilder sb,
            String title,
            String content,
            boolean isMarkdown,
            boolean required) throws StudyNotesException {
        if (content == null || content.isBlank()) {
            if (required) {
                throw new StudyNotesException(title + " has not been generated yet.");
            }
            return;
        }
        if (isMarkdown) {
            sb.append("## ").append(title).append("\n\n")
                    .append(content.trim()).append("\n\n");
        } else {
            sb.append("=== ").append(title.toUpperCase()).append(" ===\n\n")
                    .append(content.trim()).append("\n\n");
        }
    }

    private void ensureOutputDirectory() throws StudyNotesException {
        try {
            Files.createDirectories(outputDirectory);
        } catch (IOException e) {
            throw new StudyNotesException("Could not create output directory: " + outputDirectory, e);
        }
    }

    private String resolveFileName(
            PDFInfo pdf,
            NoteSection section,
            ExportFormat format,
            String customFileName) {

        String baseName;
        if (customFileName != null && !customFileName.isBlank()) {
            baseName = customFileName.trim();
            // Strip extension if user typed .md or .txt
            if (baseName.toLowerCase().endsWith(".md") || baseName.toLowerCase().endsWith(".txt")) {
                baseName = baseName.substring(0, baseName.lastIndexOf('.'));
            }
        } else {
            String pdfName = pdf.getFileName();
            int dot = pdfName.lastIndexOf('.');
            String pdfBase = (dot > 0) ? pdfName.substring(0, dot) : pdfName;
            baseName = pdfBase + "_" + section.getSuffix();
        }

        String sanitized = sanitizeFileName(baseName);
        if (sanitized.isBlank()) {
            sanitized = "study_notes";
        }
        return sanitized + format.getExtension();
    }

    private String sanitizeFileName(String name) {
        // Remove path separators and illegal characters across Windows/Linux/macOS
        return name.replaceAll("[\\\\/:*?\"<>|]", "_")
                .replaceAll("\\s+", "_")
                .replaceAll("_+", "_")
                .replaceAll("^_+|_+$", "");
    }
}
