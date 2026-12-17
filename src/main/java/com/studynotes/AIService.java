package com.studynotes;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Communicates with a Generative AI API (Google Gemini or OpenAI-compatible)
 * using Java's built-in HttpClient and Gson.
 */
public class AIService {

    @FunctionalInterface
    public interface ChunkPromptBuilder {
        String buildPrompt(int chunkIndex, int totalChunks, String chunkText);
    }

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(15);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(90);
    private static final Duration OLLAMA_PROBE_TIMEOUT = Duration.ofMillis(900);
    private static final String DEFAULT_OLLAMA_TAGS_URL = "http://localhost:11434/api/tags";
    private static final int MAX_PARALLEL_CHUNKS = 4;

    private final AIConfig config;
    private final HttpClient httpClient;
    private final Gson gson;

    public AIService() {
        this(AIConfig.fromEnvironment());
    }

    public AIService(AIConfig config) {
        this(config, HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .build());
    }

    protected AIService(AIConfig config, HttpClient httpClient) {
        this.config = config;
        this.httpClient = httpClient;
        this.gson = new Gson();
    }

    public AIConfig getConfig() {
        return config;
    }

    public boolean isConfigured() {
        return config.isConfigured();
    }

    /**
     * When no API key is set and AI_PROVIDER is not forced, checks if a local
     * Ollama server is running with an installed model and activates it automatically.
     */
    public static AIConfig resolveConfigWithLocalFallback(AIConfig baseConfig) {
        HttpClient probeClient = HttpClient.newBuilder()
                .connectTimeout(OLLAMA_PROBE_TIMEOUT)
                .build();
        return resolveConfigWithLocalFallback(
                baseConfig,
                DEFAULT_OLLAMA_TAGS_URL,
                probeClient,
                System.getenv("AI_PROVIDER"),
                System.getenv("AI_MODEL"));
    }

    static AIConfig resolveConfigWithLocalFallback(
            AIConfig baseConfig,
            String tagsUrl,
            HttpClient probeClient,
            String explicitProvider,
            String explicitModel) {
        if (baseConfig.isConfigured()) {
            return baseConfig;
        }
        if (explicitProvider != null && !explicitProvider.isBlank()) {
            return baseConfig;
        }

        Optional<String> detectedModel = detectLocalOllamaModel(tagsUrl, probeClient);
        if (detectedModel.isPresent()) {
            String chosenModel = (explicitModel != null && !explicitModel.isBlank())
                    ? explicitModel.trim()
                    : detectedModel.get();
            return new AIConfig(
                    AIConfig.PROVIDER_OLLAMA,
                    "",
                    chosenModel,
                    AIConfig.DEFAULT_OLLAMA_ENDPOINT);
        }
        return baseConfig;
    }

    private static Optional<String> detectLocalOllamaModel(String tagsUrl, HttpClient probeClient) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(tagsUrl))
                    .timeout(OLLAMA_PROBE_TIMEOUT)
                    .GET()
                    .build();
            HttpResponse<String> response = probeClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200 || response.body() == null) {
                return Optional.empty();
            }
            JsonElement parsed = JsonParser.parseString(response.body());
            if (!parsed.isJsonObject()) {
                return Optional.empty();
            }
            JsonObject root = parsed.getAsJsonObject();
            if (!root.has("models") || !root.get("models").isJsonArray()) {
                return Optional.empty();
            }
            JsonArray models = root.getAsJsonArray("models");
            if (models.isEmpty()) {
                return Optional.empty();
            }
            JsonObject first = models.get(0).getAsJsonObject();
            if (first.has("name") && !first.get("name").isJsonNull()) {
                String name = first.get("name").getAsString().trim();
                return name.isEmpty() ? Optional.empty() : Optional.of(name);
            }
        } catch (Exception ignored) {
            // Ollama not running or unreachable; keep base configuration
        }
        return Optional.empty();
    }

    /**
     * Processes multiple document chunks concurrently using a bounded thread pool
     * and returns the generated responses in the original chunk order.
     */
    public List<String> generateForChunks(
            List<String> chunks,
            String systemPrompt,
            ChunkPromptBuilder promptBuilder,
            Consumer<String> progressCallback) throws StudyNotesException {

        if (chunks == null || chunks.isEmpty()) {
            return List.of();
        }
        if (chunks.size() == 1) {
            progressCallback.accept("Processing section 1 of 1...");
            return List.of(generateContent(systemPrompt, promptBuilder.buildPrompt(0, 1, chunks.get(0))));
        }

        int total = chunks.size();
        int poolSize = Math.min(MAX_PARALLEL_CHUNKS, total);
        progressCallback.accept("Processing " + total + " sections in parallel...");

        ExecutorService executor = Executors.newFixedThreadPool(poolSize, runnable -> {
            Thread thread = new Thread(runnable, "ai-chunk-worker");
            thread.setDaemon(true);
            return thread;
        });

        AtomicInteger completed = new AtomicInteger(0);
        try {
            List<CompletableFuture<String>> futures = new ArrayList<>(total);
            for (int i = 0; i < total; i++) {
                final int index = i;
                final String chunkText = chunks.get(i);
                futures.add(CompletableFuture.supplyAsync(() -> {
                    try {
                        String prompt = promptBuilder.buildPrompt(index, total, chunkText);
                        String result = generateContent(systemPrompt, prompt);
                        int done = completed.incrementAndGet();
                        progressCallback.accept("Completed section " + done + " of " + total + ".");
                        return result;
                    } catch (StudyNotesException e) {
                        throw new CompletionException(e);
                    }
                }, executor));
            }

            List<String> results = new ArrayList<>(total);
            for (CompletableFuture<String> future : futures) {
                try {
                    results.add(future.join());
                } catch (CompletionException e) {
                    Throwable cause = e.getCause();
                    if (cause instanceof StudyNotesException studyEx) {
                        throw studyEx;
                    }
                    throw new StudyNotesException("Failed while processing document sections.", cause);
                }
            }
            return results;
        } finally {
            executor.shutdownNow();
        }
    }

    /**
     * Sends a system instruction and user prompt to the configured Generative AI model
     * and returns the generated plain-text response.
     */
    public String generateContent(String systemPrompt, String userPrompt) throws StudyNotesException {
        if (!config.isConfigured()) {
            throw new StudyNotesException(config.getSetupInstructions());
        }

        if (userPrompt == null || userPrompt.isBlank()) {
            throw new StudyNotesException("Prompt cannot be empty.");
        }

        String provider = config.getProvider();
        if (!AIConfig.PROVIDER_GEMINI.equals(provider)
                && !AIConfig.PROVIDER_OPENAI.equals(provider)
                && !AIConfig.PROVIDER_OLLAMA.equals(provider)) {
            throw new StudyNotesException(
                    "Unsupported AI_PROVIDER '" + provider
                            + "'. Supported values: 'gemini', 'openai', 'ollama'.");
        }

        HttpRequest request = buildHttpRequest(systemPrompt, userPrompt);
        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException e) {
            throw new StudyNotesException(
                    "The AI service timed out while processing your request. Please try again.", e);
        } catch (IOException e) {
            throw new StudyNotesException(
                    "Network error while connecting to the AI API (" + config.getEndpoint() + "). "
                            + "Please check your internet connection and endpoint settings.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new StudyNotesException("The AI request was interrupted.", e);
        }

        int statusCode = response.statusCode();
        String body = response.body();

        if (statusCode < 200 || statusCode >= 300) {
            String apiError = extractErrorMessage(body);
            throw new StudyNotesException(buildHttpErrorMessage(statusCode, apiError));
        }

        String generatedText = parseResponseText(body);
        if (generatedText == null || generatedText.isBlank()) {
            throw new StudyNotesException(
                    "The AI service returned an empty response. Please try again.");
        }

        return generatedText.trim();
    }

    private HttpRequest buildHttpRequest(String systemPrompt, String userPrompt) throws StudyNotesException {
        URI uri;
        try {
            uri = URI.create(config.getEndpoint());
        } catch (IllegalArgumentException e) {
            throw new StudyNotesException("Invalid AI_API_ENDPOINT URL: " + config.getEndpoint(), e);
        }

        String payload;
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(uri)
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/json");

        if (isOpenAICompatible(config.getProvider())) {
            payload = buildOpenAIPayload(systemPrompt, userPrompt);
            if (config.hasApiKey()) {
                builder.header("Authorization", "Bearer " + config.getApiKey());
            }
        } else {
            payload = buildGeminiPayload(systemPrompt, userPrompt);
            builder.header("x-goog-api-key", config.getApiKey());
        }

        return builder.POST(HttpRequest.BodyPublishers.ofString(payload)).build();
    }

    String buildGeminiPayload(String systemPrompt, String userPrompt) {
        JsonObject root = new JsonObject();

        if (systemPrompt != null && !systemPrompt.isBlank()) {
            JsonObject sysPart = new JsonObject();
            sysPart.addProperty("text", systemPrompt);
            JsonArray sysParts = new JsonArray();
            sysParts.add(sysPart);
            JsonObject sysInstruction = new JsonObject();
            sysInstruction.add("parts", sysParts);
            root.add("systemInstruction", sysInstruction);
        }

        JsonObject userPart = new JsonObject();
        userPart.addProperty("text", userPrompt);
        JsonArray userParts = new JsonArray();
        userParts.add(userPart);

        JsonObject content = new JsonObject();
        content.addProperty("role", "user");
        content.add("parts", userParts);

        JsonArray contents = new JsonArray();
        contents.add(content);
        root.add("contents", contents);

        JsonObject generationConfig = new JsonObject();
        generationConfig.addProperty("temperature", 0.2);
        root.add("generationConfig", generationConfig);

        return gson.toJson(root);
    }

    String buildOpenAIPayload(String systemPrompt, String userPrompt) {
        JsonObject root = new JsonObject();
        root.addProperty("model", config.getModel());
        root.addProperty("temperature", 0.2);

        JsonArray messages = new JsonArray();
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            JsonObject systemMessage = new JsonObject();
            systemMessage.addProperty("role", "system");
            systemMessage.addProperty("content", systemPrompt);
            messages.add(systemMessage);
        }

        JsonObject userMessage = new JsonObject();
        userMessage.addProperty("role", "user");
        userMessage.addProperty("content", userPrompt);
        messages.add(userMessage);

        root.add("messages", messages);
        return gson.toJson(root);
    }

    String parseResponseText(String responseBody) throws StudyNotesException {
        if (responseBody == null || responseBody.isBlank()) {
            throw new StudyNotesException("Received an empty response body from the AI service.");
        }

        JsonObject root;
        try {
            JsonElement parsed = JsonParser.parseString(responseBody);
            if (!parsed.isJsonObject()) {
                throw new StudyNotesException("Invalid JSON response format from AI service.");
            }
            root = parsed.getAsJsonObject();
        } catch (JsonSyntaxException e) {
            throw new StudyNotesException("Failed to parse JSON response from AI service.", e);
        }

        if (isOpenAICompatible(config.getProvider())) {
            return parseOpenAIResponse(root);
        }
        return parseGeminiResponse(root);
    }

    private boolean isOpenAICompatible(String provider) {
        return AIConfig.PROVIDER_OPENAI.equals(provider) || AIConfig.PROVIDER_OLLAMA.equals(provider);
    }

    private String parseGeminiResponse(JsonObject root) throws StudyNotesException {
        if (root.has("promptFeedback") && root.get("promptFeedback").isJsonObject()) {
            JsonObject feedback = root.getAsJsonObject("promptFeedback");
            if (feedback.has("blockReason")) {
                throw new StudyNotesException(
                        "The AI model blocked the request (" + feedback.get("blockReason").getAsString() + ").");
            }
        }

        if (!root.has("candidates") || !root.get("candidates").isJsonArray()) {
            throw new StudyNotesException("AI response did not include any generated candidates.");
        }

        JsonArray candidates = root.getAsJsonArray("candidates");
        if (candidates.isEmpty()) {
            throw new StudyNotesException("AI model returned zero candidates.");
        }

        JsonObject firstCandidate = candidates.get(0).getAsJsonObject();
        if (!firstCandidate.has("content") || !firstCandidate.get("content").isJsonObject()) {
            String reason = firstCandidate.has("finishReason")
                    ? firstCandidate.get("finishReason").getAsString()
                    : "unknown";
            throw new StudyNotesException("AI candidate contained no content (finishReason: " + reason + ").");
        }

        JsonObject content = firstCandidate.getAsJsonObject("content");
        if (!content.has("parts") || !content.get("parts").isJsonArray()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        for (JsonElement partElement : content.getAsJsonArray("parts")) {
            if (partElement.isJsonObject()) {
                JsonObject partObj = partElement.getAsJsonObject();
                if (partObj.has("text") && !partObj.get("text").isJsonNull()) {
                    sb.append(partObj.get("text").getAsString());
                }
            }
        }
        return sb.toString();
    }

    private String parseOpenAIResponse(JsonObject root) throws StudyNotesException {
        if (!root.has("choices") || !root.get("choices").isJsonArray()) {
            throw new StudyNotesException("AI response did not include any choices.");
        }

        JsonArray choices = root.getAsJsonArray("choices");
        if (choices.isEmpty()) {
            throw new StudyNotesException("AI model returned zero choices.");
        }

        JsonObject firstChoice = choices.get(0).getAsJsonObject();
        if (!firstChoice.has("message") || !firstChoice.get("message").isJsonObject()) {
            throw new StudyNotesException("AI response choice did not include a message.");
        }

        JsonObject message = firstChoice.getAsJsonObject("message");
        if (!message.has("content") || message.get("content").isJsonNull()) {
            return "";
        }
        return message.get("content").getAsString();
    }

    private String extractErrorMessage(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonElement parsed = JsonParser.parseString(body);
            if (!parsed.isJsonObject()) {
                return null;
            }
            JsonObject root = parsed.getAsJsonObject();
            if (root.has("error") && root.get("error").isJsonObject()) {
                JsonObject err = root.getAsJsonObject("error");
                if (err.has("message") && !err.get("message").isJsonNull()) {
                    return err.get("message").getAsString();
                }
            }
            if (root.has("message") && !root.get("message").isJsonNull()) {
                return root.get("message").getAsString();
            }
        } catch (JsonSyntaxException ignored) {
            // Fall through to generic HTTP error message
        }
        return null;
    }

    private String buildHttpErrorMessage(int statusCode, String apiError) {
        String base;
        if (statusCode == 401 || statusCode == 403) {
            base = "Authentication failed (HTTP " + statusCode + "). Please verify your API key and permissions.";
        } else if (statusCode == 404) {
            if (AIConfig.PROVIDER_OLLAMA.equals(config.getProvider())) {
                base = "Ollama model '" + config.getModel() + "' was not found (HTTP 404). "
                        + "Install it with: ollama pull " + config.getModel();
            } else {
                base = "AI endpoint or model not found (HTTP 404). Check AI_MODEL ('"
                        + config.getModel() + "') and AI_API_ENDPOINT.";
            }
        } else if (statusCode == 429) {
            base = "AI API rate limit or quota exceeded (HTTP 429). Please wait a moment and try again.";
        } else {
            base = "AI API request failed with HTTP status " + statusCode + ".";
        }
        return (apiError != null && !apiError.isBlank()) ? base + "\nDetails: " + apiError : base;
    }
}
