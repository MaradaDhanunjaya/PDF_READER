package com.studynotes;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for AI configuration, text chunking, summary/important points/definitions,
 * flashcards parsing/generation, practice questions, and document-grounded Q&A.
 */
class StudyNotesServicesTest {

    @Test
    void aiConfig_missingApiKey_throwsSetupInstructionsOnCall() {
        AIConfig emptyConfig = AIConfig.fromEnvLookup(key -> null);
        assertFalse(emptyConfig.hasApiKey());
        assertEquals(AIConfig.PROVIDER_GEMINI, emptyConfig.getProvider());

        AIService aiService = new AIService(emptyConfig);
        StudyNotesException ex = assertThrows(
                StudyNotesException.class,
                () -> aiService.generateContent("system", "hello"));
        assertTrue(ex.getMessage().contains("GEMINI_API_KEY"));
        assertTrue(ex.getMessage().contains("AI_API_KEY"));
    }

    @Test
    void aiConfig_customOpenAIEnvVars_appliedCorrectly() {
        Map<String, String> env = new HashMap<>();
        env.put("AI_PROVIDER", "openai");
        env.put("OPENAI_API_KEY", "test-key");
        env.put("AI_MODEL", "gpt-4.1-mini");
        env.put("AI_API_ENDPOINT", "https://example.local/v1/chat/completions");

        AIConfig config = AIConfig.fromEnvLookup(env::get);

        assertTrue(config.hasApiKey());
        assertEquals("openai", config.getProvider());
        assertEquals("gpt-4.1-mini", config.getModel());
        assertEquals("https://example.local/v1/chat/completions", config.getEndpoint());
    }

    @Test
    void aiConfig_ollamaProvider_requiresNoApiKey() {
        Map<String, String> env = new HashMap<>();
        env.put("AI_PROVIDER", "ollama");

        AIConfig config = AIConfig.fromEnvLookup(env::get);

        assertEquals(AIConfig.PROVIDER_OLLAMA, config.getProvider());
        assertFalse(config.requiresApiKey());
        assertTrue(config.isConfigured());
        assertEquals(AIConfig.DEFAULT_OLLAMA_MODEL, config.getModel());
        assertEquals(AIConfig.DEFAULT_OLLAMA_ENDPOINT, config.getEndpoint());
    }

    @Test
    void aiService_parsesGeminiAndOpenAiResponses() throws Exception {
        AIService geminiService = new AIService(new AIConfig("gemini", "k", null, null));
        String geminiJson = """
                {
                  "candidates": [{
                    "content": {
                      "parts": [{"text": "Mitochondria generate ATP."}]
                    }
                  }]
                }
                """;
        assertEquals("Mitochondria generate ATP.", geminiService.parseResponseText(geminiJson));

        AIService openaiService = new AIService(new AIConfig("openai", "k", null, null));
        String openaiJson = """
                {
                  "choices": [{
                    "message": {
                      "content": "ATP is cellular energy."
                    }
                  }]
                }
                """;
        assertEquals("ATP is cellular energy.", openaiService.parseResponseText(openaiJson));
    }

    @Test
    void textChunker_splitsLargeTextAndSelectsRelevantChunks() {
        StringBuilder large = new StringBuilder();
        for (int i = 0; i < 60; i++) {
            large.append("Paragraph ").append(i).append(": General background content on biology.\n\n");
        }
        large.append("Special section: Mitosis produces two identical diploid daughter cells.\n\n");

        List<String> chunks = TextChunker.splitIntoChunks(large.toString(), 600, 100);
        assertTrue(chunks.size() > 3);

        List<String> relevant = TextChunker.selectRelevantChunks(
                chunks, "What does mitosis produce?", 2);
        assertEquals(2, relevant.size());
        assertTrue(relevant.stream().anyMatch(c -> c.contains("Mitosis")));
    }

    @Test
    void summaryService_generatesSummaryImportantPointsAndDefinitions() throws Exception {
        StubAIService stub = new StubAIService("Summary output from PDF.");
        SummaryService summaryService = new SummaryService(stub);

        String summary = summaryService.generateSummary("Water boils at 100 degrees Celsius at sea level.");
        assertEquals("Summary output from PDF.", summary);
        assertTrue(stub.lastUserPrompt.contains("Water boils at 100 degrees Celsius"));

        stub.nextResponse = "1. Important Topics\n- States of Matter";
        String points = summaryService.generateImportantPoints("Water boils at 100 C.");
        assertTrue(points.contains("Important Topics"));

        stub.nextResponse = "- **Boiling Point**: Temperature at which liquid turns to vapor.";
        String defs = summaryService.generateDefinitions("Boiling point is the temperature at which...");
        assertTrue(defs.contains("Boiling Point"));
    }

    @Test
    void flashcardService_parsesAndGeneratesFlashcards() throws Exception {
        String aiOutput = """
                Q: What is photosynthesis?
                A: The process by which green plants convert sunlight into chemical energy.
                ---
                **Q2:** Which pigment absorbs light?
                **A2:** Chlorophyll absorbs light inside chloroplasts.
                ---
                """;
        StubAIService stub = new StubAIService(aiOutput);
        FlashcardService service = new FlashcardService(stub);

        List<Flashcard> cards = service.generateFlashcards("Plants use chlorophyll for photosynthesis.");
        assertEquals(2, cards.size());
        assertEquals("What is photosynthesis?", cards.get(0).getQuestion());
        assertTrue(cards.get(0).getAnswer().contains("chemical energy"));
        assertEquals("Which pigment absorbs light?", cards.get(1).getQuestion());
        assertTrue(cards.get(1).getAnswer().contains("Chlorophyll"));

        String formatted = service.formatFlashcards(cards);
        assertTrue(formatted.contains("Flashcard 1:"));
        assertTrue(formatted.contains("Flashcard 2:"));
    }

    @Test
    void questionService_generatesPracticeQuestionsAndAnswersDocumentQuestions() throws Exception {
        StubAIService stub = new StubAIService(
                "PART 1: SHORT-ANSWER QUESTIONS\n1. Define osmosis.\nPART 2: MULTIPLE-CHOICE QUESTIONS\n...");
        QuestionService questionService = new QuestionService(stub);

        String practice = questionService.generatePracticeQuestions("Osmosis is water movement across a membrane.");
        assertTrue(practice.contains("SHORT-ANSWER QUESTIONS"));

        stub.nextResponse = "Osmosis is the movement of water across a semipermeable membrane.";
        String answer = questionService.answerQuestion(
                "Osmosis is the movement of water across a semipermeable membrane.",
                "What is osmosis?");
        assertTrue(answer.contains("semipermeable membrane"));

        stub.nextResponse = "Sorry, the answer is not available in the uploaded document";
        String missingAnswer = questionService.answerQuestion(
                "Osmosis is water movement.",
                "Who won the 1998 World Cup?");
        assertEquals(QuestionService.NOT_AVAILABLE_MESSAGE, missingAnswer);
    }

    @Test
    void aiService_generateForChunks_preservesOrderAcrossParallelChunks() throws Exception {
        AIService echoService = new AIService(new AIConfig("gemini", "stub-key", null, null)) {
            @Override
            public String generateContent(String systemPrompt, String userPrompt) {
                return "Result:" + userPrompt;
            }
        };

        List<String> chunks = List.of("ChunkA", "ChunkB", "ChunkC");
        List<String> results = echoService.generateForChunks(
                chunks,
                "sys",
                (idx, total, text) -> (idx + 1) + "/" + total + ":" + text,
                msg -> {});

        assertEquals(List.of("Result:1/3:ChunkA", "Result:2/3:ChunkB", "Result:3/3:ChunkC"), results);
    }

    /**
     * Lightweight deterministic stub for testing study-note services without network calls.
     */
    private static class StubAIService extends AIService {
        String nextResponse;
        String lastUserPrompt;

        StubAIService(String initialResponse) {
            super(new AIConfig("gemini", "stub-key", null, null));
            this.nextResponse = initialResponse;
        }

        @Override
        public String generateContent(String systemPrompt, String userPrompt) {
            this.lastUserPrompt = userPrompt;
            return nextResponse;
        }
    }
}
