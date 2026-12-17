package com.studynotes;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration-style unit tests for {@link AIService} using an embedded local HTTP server
 * to verify real {@link java.net.http.HttpClient} requests and error handling.
 */
class AIServiceHttpTest {

    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void generateContent_geminiSuccess_returnsParsedText() throws Exception {
        String responseJson = """
                {
                  "candidates": [{
                    "content": {
                      "parts": [{"text": "Cells are the fundamental unit of life."}]
                    }
                  }]
                }
                """;
        String endpoint = startMockServer(200, responseJson);
        AIConfig config = new AIConfig("gemini", "dummy-key", "gemini-2.5-flash", endpoint);
        AIService aiService = new AIService(config);

        String result = aiService.generateContent("Be concise.", "Summarize cells.");
        assertEquals("Cells are the fundamental unit of life.", result);
    }

    @Test
    void generateContent_http401Error_throwsAuthenticationError() throws Exception {
        String errorJson = """
                {
                  "error": {
                    "code": 401,
                    "message": "Invalid API key provided."
                  }
                }
                """;
        String endpoint = startMockServer(401, errorJson);
        AIConfig config = new AIConfig("openai", "bad-key", "gpt-4o-mini", endpoint);
        AIService aiService = new AIService(config);

        StudyNotesException ex = assertThrows(
                StudyNotesException.class,
                () -> aiService.generateContent("sys", "prompt"));
        assertTrue(ex.getMessage().contains("401"));
        assertTrue(ex.getMessage().contains("Invalid API key provided."));
    }

    @Test
    void generateContent_emptyAiResponse_throwsHelpfulError() throws Exception {
        String emptyJson = """
                {
                  "choices": [{
                    "message": {
                      "content": "   "
                    }
                  }]
                }
                """;
        String endpoint = startMockServer(200, emptyJson);
        AIConfig config = new AIConfig("openai", "dummy-key", "gpt-4o-mini", endpoint);
        AIService aiService = new AIService(config);

        StudyNotesException ex = assertThrows(
                StudyNotesException.class,
                () -> aiService.generateContent("sys", "prompt"));
        assertTrue(ex.getMessage().toLowerCase().contains("empty response"));
    }

    @Test
    void generateContent_ollamaWithoutApiKey_succeeds() throws Exception {
        String responseJson = """
                {
                  "choices": [{
                    "message": {
                      "content": "Ollama local summary works without an API key."
                    }
                  }]
                }
                """;
        String endpoint = startMockServer(200, responseJson);
        AIConfig config = new AIConfig("ollama", "", "llama3.2:1b", endpoint);
        AIService aiService = new AIService(config);

        String result = aiService.generateContent("sys", "prompt");
        assertEquals("Ollama local summary works without an API key.", result);
    }

    @Test
    void resolveConfigWithLocalFallback_detectsRunningOllamaModel() throws Exception {
        String tagsJson = """
                {
                  "models": [
                    { "name": "llama3.2:1b" }
                  ]
                }
                """;
        String tagsUrl = startMockServer(200, tagsJson);
        AIConfig emptyBase = AIConfig.fromEnvLookup(k -> null);

        AIConfig resolved = AIService.resolveConfigWithLocalFallback(
                emptyBase, tagsUrl, HttpClient.newHttpClient(), null, null);

        assertEquals(AIConfig.PROVIDER_OLLAMA, resolved.getProvider());
        assertEquals("llama3.2:1b", resolved.getModel());
        assertTrue(resolved.isConfigured());
    }

    private String startMockServer(int statusCode, String responseBody) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ai", exchange -> {
            byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(statusCode, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/ai";
    }
}
