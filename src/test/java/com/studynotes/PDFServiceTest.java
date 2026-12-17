package com.studynotes;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link PDFService} covering validation, text extraction,
 * empty/scanned PDFs, corrupted files, and password-protected PDFs.
 */
class PDFServiceTest {

    private final PDFService pdfService = new PDFService();

    @TempDir
    Path tempDir;

    @Test
    void loadAndExtract_validMultiPagePdf_extractsTextAndMetadata() throws Exception {
        Path pdf = createSamplePdf(
                tempDir.resolve("photosynthesis.pdf"),
                "Photosynthesis converts light energy into chemical energy.",
                "Chlorophyll absorbs sunlight inside plant chloroplasts."
        );

        PDFInfo info = pdfService.loadAndExtract(pdf.toString());

        assertEquals("photosynthesis.pdf", info.getFileName());
        assertEquals(2, info.getPageCount());
        assertTrue(info.getExtractedText().contains("Photosynthesis"));
        assertTrue(info.getExtractedText().contains("Chlorophyll"));
        assertTrue(info.getWordCount() >= 10);
        assertTrue(info.getFileSizeBytes() > 0);
    }

    @Test
    void loadAndExtract_pathWithSurroundingQuotes_succeeds() throws Exception {
        Path pdf = createSamplePdf(tempDir.resolve("quoted.pdf"), "Java is an object-oriented language.");
        String quotedPath = "\"" + pdf.toString() + "\"";

        PDFInfo info = pdfService.loadAndExtract(quotedPath);

        assertEquals(1, info.getPageCount());
        assertTrue(info.getExtractedText().contains("Java"));
    }

    @Test
    void loadAndExtract_invalidOrMissingPath_throwsHelpfulException() {
        assertThrows(StudyNotesException.class, () -> pdfService.loadAndExtract(""));
        assertThrows(StudyNotesException.class, () -> pdfService.loadAndExtract(null));

        Path missing = tempDir.resolve("does_not_exist.pdf");
        StudyNotesException ex = assertThrows(
                StudyNotesException.class,
                () -> pdfService.loadAndExtract(missing.toString()));
        assertTrue(ex.getMessage().contains("File not found"));
    }

    @Test
    void loadAndExtract_directoryPath_throwsException() {
        StudyNotesException ex = assertThrows(
                StudyNotesException.class,
                () -> pdfService.loadAndExtract(tempDir.toString()));
        assertTrue(ex.getMessage().toLowerCase().contains("directory"));
    }

    @Test
    void loadAndExtract_nonPdfExtension_throwsUnsupportedFormat() throws IOException {
        Path txtFile = tempDir.resolve("notes.txt");
        Files.writeString(txtFile, "Not a PDF", StandardCharsets.UTF_8);

        StudyNotesException ex = assertThrows(
                StudyNotesException.class,
                () -> pdfService.loadAndExtract(txtFile.toString()));
        assertTrue(ex.getMessage().contains(".pdf"));
    }

    @Test
    void loadAndExtract_zeroBytePdf_throwsEmptyError() throws IOException {
        Path emptyFile = tempDir.resolve("empty.pdf");
        Files.write(emptyFile, new byte[0]);

        StudyNotesException ex = assertThrows(
                StudyNotesException.class,
                () -> pdfService.loadAndExtract(emptyFile.toString()));
        assertTrue(ex.getMessage().toLowerCase().contains("empty"));
    }

    @Test
    void loadAndExtract_zeroPagePdf_throwsEmptyPdfError() throws IOException {
        Path zeroPagePdf = tempDir.resolve("zero_pages.pdf");
        try (PDDocument doc = new PDDocument()) {
            doc.save(zeroPagePdf.toFile());
        }

        StudyNotesException ex = assertThrows(
                StudyNotesException.class,
                () -> pdfService.loadAndExtract(zeroPagePdf.toString()));
        assertTrue(ex.getMessage().contains("0 pages"));
    }

    @Test
    void loadAndExtract_pdfWithoutText_throwsScannedOrNoTextError() throws IOException {
        Path blankPagePdf = tempDir.resolve("scanned_like.pdf");
        try (PDDocument doc = new PDDocument()) {
            doc.addPage(new PDPage());
            doc.save(blankPagePdf.toFile());
        }

        StudyNotesException ex = assertThrows(
                StudyNotesException.class,
                () -> pdfService.loadAndExtract(blankPagePdf.toString()));
        assertTrue(ex.getMessage().toLowerCase().contains("no extractable text"));
    }

    @Test
    void loadAndExtract_corruptedPdf_throwsReadableError() throws IOException {
        Path corruptPdf = tempDir.resolve("corrupt.pdf");
        Files.writeString(corruptPdf, "%PDF-1.7\nThis is corrupted binary garbage %%%", StandardCharsets.UTF_8);

        StudyNotesException ex = assertThrows(
                StudyNotesException.class,
                () -> pdfService.loadAndExtract(corruptPdf.toString()));
        assertTrue(ex.getMessage().toLowerCase().contains("corrupted"));
    }

    @Test
    void loadAndExtract_passwordProtectedPdf_throwsPasswordError() throws IOException {
        Path encryptedPdf = tempDir.resolve("protected.pdf");
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("Confidential content");
                cs.endText();
            }
            AccessPermission ap = new AccessPermission();
            StandardProtectionPolicy policy = new StandardProtectionPolicy("owner123", "user123", ap);
            policy.setEncryptionKeyLength(128);
            doc.protect(policy);
            doc.save(encryptedPdf.toFile());
        }

        StudyNotesException ex = assertThrows(
                StudyNotesException.class,
                () -> pdfService.loadAndExtract(encryptedPdf.toString()));
        assertTrue(ex.getMessage().toLowerCase().contains("password-protected"));
    }

    private Path createSamplePdf(Path target, String... pageLines) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            for (String line : pageLines) {
                PDPage page = new PDPage();
                doc.addPage(page);
                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    cs.beginText();
                    cs.setFont(font, 12);
                    cs.newLineAtOffset(50, 700);
                    cs.showText(line);
                    cs.endText();
                }
            }
            doc.save(target.toFile());
        }
        return target;
    }
}
