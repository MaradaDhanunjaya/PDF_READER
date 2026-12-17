package com.studynotes;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Handles PDF file validation, loading, and text extraction using Apache PDFBox.
 */
public class PDFService {

    private static final int HEADER_INSPECTION_BYTES = 1024;

    /**
     * Validates the provided PDF path, loads the PDF using Apache PDFBox,
     * and extracts its text content.
     *
     * @param rawPath file path entered by the user (may contain surrounding quotes)
     * @return extracted PDF metadata and text
     * @throws StudyNotesException if validation or extraction fails
     */
    public PDFInfo loadAndExtract(String rawPath) throws StudyNotesException {
        Path pdfPath = validatePath(rawPath);
        File pdfFile = pdfPath.toFile();

        long fileSize;
        try {
            fileSize = Files.size(pdfPath);
        } catch (IOException e) {
            throw new StudyNotesException("Unable to read file size for: " + pdfPath, e);
        }

        if (fileSize == 0) {
            throw new StudyNotesException("The selected PDF file is completely empty (0 bytes).");
        }

        if (!hasPdfHeader(pdfPath)) {
            throw new StudyNotesException(
                    "The file does not appear to be a valid PDF document (missing %PDF- header).");
        }

        try (PDDocument document = Loader.loadPDF(pdfFile)) {
            int pageCount = document.getNumberOfPages();
            if (pageCount == 0) {
                throw new StudyNotesException("The uploaded PDF is empty (0 pages).");
            }

            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            String rawText = stripper.getText(document);
            String cleanedText = normalizeExtractedText(rawText);

            if (cleanedText.isBlank()) {
                throw new StudyNotesException(
                        "No extractable text was found in this PDF (" + pageCount + " page(s)). "
                                + "It may be a scanned/image-only PDF or contain only non-text graphics.");
            }

            return new PDFInfo(pdfPath, fileSize, pageCount, cleanedText);
        } catch (InvalidPasswordException e) {
            throw new StudyNotesException(
                    "This PDF is password-protected. Please remove the password and try again.", e);
        } catch (IOException e) {
            throw new StudyNotesException(
                    "Could not read the PDF file. The file may be corrupted or invalid.", e);
        }
    }

    /**
     * Cleans and validates that the path points to an existing readable .pdf file.
     */
    public Path validatePath(String rawPath) throws StudyNotesException {
        if (rawPath == null || rawPath.trim().isEmpty()) {
            throw new StudyNotesException("PDF file path cannot be empty.");
        }

        String sanitized = stripSurroundingQuotes(rawPath.trim());
        if (sanitized.isEmpty()) {
            throw new StudyNotesException("PDF file path cannot be empty.");
        }

        Path path;
        try {
            path = Paths.get(sanitized).toAbsolutePath().normalize();
        } catch (InvalidPathException e) {
            throw new StudyNotesException("Invalid file path format: " + sanitized, e);
        }

        if (!Files.exists(path)) {
            throw new StudyNotesException("File not found: " + path);
        }

        if (Files.isDirectory(path)) {
            throw new StudyNotesException("The provided path is a directory, not a PDF file: " + path);
        }

        if (!Files.isReadable(path)) {
            throw new StudyNotesException("The file is not readable (check permissions): " + path);
        }

        String fileName = path.getFileName().toString().toLowerCase();
        if (!fileName.endsWith(".pdf")) {
            throw new StudyNotesException(
                    "Unsupported file format. Please select a file with a .pdf extension.");
        }

        return path;
    }

    /**
     * Checks the file's leading bytes for the PDF signature (%PDF-).
     */
    private boolean hasPdfHeader(Path path) throws StudyNotesException {
        byte[] buffer = new byte[HEADER_INSPECTION_BYTES];
        try (InputStream in = Files.newInputStream(path)) {
            int bytesRead = in.read(buffer);
            if (bytesRead <= 0) {
                return false;
            }
            String header = new String(buffer, 0, bytesRead, StandardCharsets.US_ASCII);
            return header.contains("%PDF-");
        } catch (IOException e) {
            throw new StudyNotesException("Unable to inspect PDF file header: " + path, e);
        }
    }

    private String stripSurroundingQuotes(String value) {
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return value.substring(1, value.length() - 1).trim();
            }
        }
        return value;
    }

    private String normalizeExtractedText(String text) {
        if (text == null) {
            return "";
        }
        // Collapse excessive blank lines while preserving readable paragraph breaks.
        return text.replace("\r\n", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
    }
}
