package com.studynotes;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link FileService} saving generated notes to .md and .txt files.
 */
class FileServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void saveNotes_allSectionsMarkdown_writesFormattedFile() throws Exception {
        Path outputDir = tempDir.resolve("output");
        FileService fileService = new FileService(outputDir);
        StudyNotesSession session = createPopulatedSession();

        Path saved = fileService.saveNotes(
                session,
                FileService.NoteSection.ALL,
                FileService.ExportFormat.MARKDOWN,
                null);

        assertTrue(Files.exists(saved));
        assertTrue(saved.getFileName().toString().endsWith(".md"));
        String content = Files.readString(saved, StandardCharsets.UTF_8);
        assertTrue(content.contains("# Study Notes: biology_ch1.pdf"));
        assertTrue(content.contains("## Summary"));
        assertTrue(content.contains("## Important Points"));
        assertTrue(content.contains("## Definitions"));
        assertTrue(content.contains("## Flashcards"));
        assertTrue(content.contains("## Practice Questions"));
        assertTrue(content.contains("Responsible AI Notice"));
    }

    @Test
    void saveNotes_singleSectionTextWithCustomName_sanitizesFilenameAndWritesTxt() throws Exception {
        Path outputDir = tempDir.resolve("output");
        FileService fileService = new FileService(outputDir);
        StudyNotesSession session = createPopulatedSession();

        Path saved = fileService.saveNotes(
                session,
                FileService.NoteSection.SUMMARY,
                FileService.ExportFormat.TEXT,
                "my:custom/notes*file.txt");

        assertTrue(Files.exists(saved));
        assertEquals("my_custom_notes_file.txt", saved.getFileName().toString());
        String content = Files.readString(saved, StandardCharsets.UTF_8);
        assertTrue(content.contains("=== SUMMARY ==="));
        assertTrue(content.contains("Cells are the basic unit of life."));
        assertFalse(content.contains("FLASHCARDS"));
    }

    @Test
    void saveNotes_ungeneratedSection_throwsHelpfulException() {
        FileService fileService = new FileService(tempDir.resolve("output"));
        StudyNotesSession session = new StudyNotesSession();
        session.setCurrentPdf(new PDFInfo(tempDir.resolve("sample.pdf"), 1024, 2, "Some text"));

        StudyNotesException ex = assertThrows(
                StudyNotesException.class,
                () -> fileService.saveNotes(
                        session,
                        FileService.NoteSection.SUMMARY,
                        FileService.ExportFormat.MARKDOWN,
                        null));
        assertTrue(ex.getMessage().contains("not been generated"));
    }

    private StudyNotesSession createPopulatedSession() {
        StudyNotesSession session = new StudyNotesSession();
        session.setCurrentPdf(new PDFInfo(tempDir.resolve("biology_ch1.pdf"), 2048, 4, "Cells are life."));
        session.setSummary("Cells are the basic unit of life.");
        session.setImportantPoints("1. Important Topics\n- Cell Theory");
        session.setDefinitions("- **Cell**: Basic structural unit of organisms.");
        session.setFlashcards(List.of(new Flashcard("What is a cell?", "The basic unit of life.")));
        session.setPracticeQuestions("PART 1: SHORT-ANSWER QUESTIONS\n1. What is cell theory?");
        return session;
    }
}
