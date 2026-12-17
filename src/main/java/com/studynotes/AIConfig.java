package com.studynotes;

import java.util.Locale;
import java.util.function.Function;

/**
 * Holds Generative AI configuration loaded from environment variables.
 * Never hardcodes API keys.
 */
public class AIConfig {

    public static final String PROVIDER_GEMINI = "gemini";
    public static final String PROVIDER_OPENAI = "openai";
    public static final String PROVIDER_OLLAMA = "ollama";

    public static final String DEFAULT_GEMINI_MODEL = "gemini-2.5-flash";
    public static final String DEFAULT_OPENAI_MODEL = "gpt-4o-mini";
    public static final String DEFAULT_OLLAMA_MODEL = "llama3.2:1b";

    public static final String GEMINI_ENDPOINT_TEMPLATE =
            "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent";
    public static final String DEFAULT_OPENAI_ENDPOINT =
            "https://api.openai.com/v1/chat/completions";
    public static final String DEFAULT_OLLAMA_ENDPOINT =
            "http://localhost:11434/v1/chat/completions";

    private final String provider;
    private final String apiKey;
    private final String model;
    private final String endpoint;

    public AIConfig(String provider, String apiKey, String model, String endpoint) {
        this.provider = normalizeProvider(provider);
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = (model == null || model.isBlank()) ? defaultModelFor(this.provider) : model.trim();
        this.endpoint = (endpoint == null || endpoint.isBlank())
                ? defaultEndpointFor(this.provider, this.model)
                : endpoint.trim();
    }

    /**
     * Loads AI configuration from system environment variables.
     * Supports AI_PROVIDER, AI_API_KEY (or GEMINI_API_KEY / OPENAI_API_KEY),
     * AI_MODEL, and AI_API_ENDPOINT.
     */
    public static AIConfig fromEnvironment() {
        return fromEnvLookup(System::getenv);
    }

    static AIConfig fromEnvLookup(Function<String, String> env) {
        String provider = normalizeProvider(env.apply("AI_PROVIDER"));
        String model = trimToNull(env.apply("AI_MODEL"));
        String endpoint = trimToNull(env.apply("AI_API_ENDPOINT"));

        String apiKey = trimToNull(env.apply("AI_API_KEY"));
        if (apiKey == null) {
            if (PROVIDER_OPENAI.equals(provider)) {
                apiKey = trimToNull(env.apply("OPENAI_API_KEY"));
            } else {
                apiKey = trimToNull(env.apply("GEMINI_API_KEY"));
            }
        }

        return new AIConfig(provider, apiKey, model, endpoint);
    }

    public boolean hasApiKey() {
        return !apiKey.isBlank();
    }

    public boolean requiresApiKey() {
        return !PROVIDER_OLLAMA.equals(provider);
    }

    public boolean isConfigured() {
        return !requiresApiKey() || hasApiKey();
    }

    public String getProvider() {
        return provider;
    }

    public String getApiKey() {
        return apiKey;
    }

    public String getModel() {
        return model;
    }

    public String getEndpoint() {
        return endpoint;
    }

    /**
     * Returns clear setup instructions when no API key is configured.
     */
    public String getSetupInstructions() {
        return "AI API key is not configured.\n"
                + "Please set an API key in your environment variables before running AI features:\n\n"
                + "Option 1 - Google Gemini (default):\n"
                + "  Windows PowerShell:  $env:GEMINI_API_KEY=\"your-api-key-here\"\n"
                + "  Windows CMD:         set GEMINI_API_KEY=your-api-key-here\n"
                + "  macOS / Linux:       export GEMINI_API_KEY=\"your-api-key-here\"\n\n"
                + "Option 2 - OpenAI / OpenAI-compatible API:\n"
                + "  Windows PowerShell:  $env:AI_PROVIDER=\"openai\"; $env:AI_API_KEY=\"your-api-key-here\"\n"
                + "  macOS / Linux:       export AI_PROVIDER=\"openai\" AI_API_KEY=\"your-api-key-here\"\n\n"
                + "Option 3 - Local Ollama (NO API key required):\n"
                + "  1. Pull a local model:  ollama pull llama3.2:1b\n"
                + "  2. Run with:            $env:AI_PROVIDER=\"ollama\"; .\\run.ps1\n"
                + "     (Auto-detected automatically when Ollama has a model installed.)\n\n"
                + "Optional overrides: AI_MODEL (current: " + model + "), "
                + "AI_API_ENDPOINT (current: " + endpoint + ").\n"
                + "Restart the application in the same terminal after setting the variable.";
    }

    private static String normalizeProvider(String rawProvider) {
        if (rawProvider == null || rawProvider.isBlank()) {
            return PROVIDER_GEMINI;
        }
        String normalized = rawProvider.trim().toLowerCase(Locale.ROOT);
        if ("openai".equals(normalized) || "openai-compatible".equals(normalized)) {
            return PROVIDER_OPENAI;
        }
        if ("gemini".equals(normalized) || "google".equals(normalized)) {
            return PROVIDER_GEMINI;
        }
        if ("ollama".equals(normalized)) {
            return PROVIDER_OLLAMA;
        }
        return normalized;
    }

    private static String defaultModelFor(String provider) {
        if (PROVIDER_OPENAI.equals(provider)) {
            return DEFAULT_OPENAI_MODEL;
        }
        if (PROVIDER_OLLAMA.equals(provider)) {
            return DEFAULT_OLLAMA_MODEL;
        }
        return DEFAULT_GEMINI_MODEL;
    }

    private static String defaultEndpointFor(String provider, String model) {
        if (PROVIDER_OPENAI.equals(provider)) {
            return DEFAULT_OPENAI_ENDPOINT;
        }
        if (PROVIDER_OLLAMA.equals(provider)) {
            return DEFAULT_OLLAMA_ENDPOINT;
        }
        return String.format(GEMINI_ENDPOINT_TEMPLATE, model);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
