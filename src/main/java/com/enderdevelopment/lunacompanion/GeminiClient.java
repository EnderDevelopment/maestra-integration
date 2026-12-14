package com.enderdevelopment.lunacompanion;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/**
 * Minimal client for the Google Gemini API (generativelanguage.googleapis.com).
 * Only uses JDK classes; no external dependency is added to the jar.
 */
public final class GeminiClient {
    private static final String API_HOST = "https://generativelanguage.googleapis.com";
    private static final Duration TIMEOUT = Duration.ofSeconds(20);
    private static final int MAX_RESPONSE_CHARS = 300;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .build();

    /**
     * Calls the Gemini generateContent endpoint with a system instruction and
     * the user's message, and returns Luna's plain-text answer.
     *
     * @param apiKey the player's integrated Gemini API key
     * @param systemPrompt the character definition
     * @param userMessage the player's chat line
     * @return Luna's reply
     * @throws IOException on network failure
     * @throws InterruptedException if the call is interrupted
     * @throws GeminiException if the API answers with an error status
     */
    public String generate(String apiKey, String systemPrompt, String userMessage)
            throws IOException, InterruptedException, GeminiException {
        String payload = buildPayload(systemPrompt, userMessage);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_HOST + "/v1beta/models/gemini-2.0-flash:generateContent?key=" + apiKey))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();

        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new GeminiException("Gemini API returned HTTP " + response.statusCode()
                    + ": " + shorten(response.body(), 120));
        }
        return extractText(response.body());
    }

    private String buildPayload(String systemPrompt, String userMessage) {
        // Hand-built JSON keeps the mod dependency-free; the user message is
        // JSON-escaped below, the system prompt is a constant in this project.
        String escapedUser = jsonEscape(userMessage);
        String escapedSystem = jsonEscape(systemPrompt);
        return "{\"systemInstruction\":{\"parts\":[{\"text\":\"" + escapedSystem
                + "\"}]},\"contents\":[{\"role\":\"user\",\"parts\":[{\"text\":\"" + escapedUser
                + "\"}]}],\"generationConfig\":{\"temperature\":0.9,\"maxOutputTokens\":80}}";
    }

    /**
     * Extracts the first candidate's text from a generateContent response.
     */
    private String extractText(String body) throws GeminiException {
        String marker = "\"text\":";
        int idx = body.indexOf(marker);
        if (idx < 0) {
            throw new GeminiException("Gemini response contained no text field");
        }
        int start = body.indexOf('"', idx + marker.length());
        if (start < 0) {
            throw new GeminiException("Malformed Gemini response");
        }
        StringBuilder sb = new StringBuilder();
        for (int i = start + 1; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '\\' && i + 1 < body.length()) {
                char next = body.charAt(++i);
                switch (next) {
                    case 'n' -> sb.append(' ');
                    case 't' -> sb.append(' ');
                    case 'r' -> { /* skip */ }
                    case 'u' -> {
                        if (i + 4 < body.length()) {
                            sb.append((char) Integer.parseInt(body.substring(i + 1, i + 5), 16));
                            i += 4;
                        }
                    }
                    default -> sb.append(next);
                }
            } else if (c == '"') {
                return shorten(sb.toString().trim(), MAX_RESPONSE_CHARS);
            } else {
                sb.append(c);
            }
        }
        return shorten(sb.toString().trim(), MAX_RESPONSE_CHARS);
    }

    private static String shorten(String text, int max) {
        if (text.length() <= max) {
            return text;
        }
        return text.substring(0, max - 1) + "…";
    }

    private static String jsonEscape(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    /** Runtime failure carrying an operator-readable message. */
    public static final class GeminiException extends Exception {
        public GeminiException(String message) {
            super(message);
        }
    }
}
