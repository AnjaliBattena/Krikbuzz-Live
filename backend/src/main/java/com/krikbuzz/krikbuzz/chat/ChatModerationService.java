
package com.krikbuzz.krikbuzz.chat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ChatModerationService {

    @Value("${GEMINI_API_KEY:}")
    private String apiKey;

    private final RestClient restClient = RestClient.create();

    private static final Set<String> BLOCKED_WORDS = Set.of(
            "stupid",
            "idiot",
            "moron",
            "fool",
            "loser",
            "dumb"
    );

    public void checkMessage(String message) {

        System.out.println("CHAT MODERATION CALLED");

        if (message == null || message.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Message cannot be empty"
            );
        }

        String normalized = message.toLowerCase().trim();

        System.out.println("MODERATING MESSAGE: " + normalized);

        boolean blocked = BLOCKED_WORDS.stream()
                .anyMatch(word -> normalized.matches(
                        "(?s).*\\b" + word + "\\b.*"
                ));

        if (blocked || normalized.contains("shut up")) {

            System.out.println("MESSAGE BLOCKED BY LOCAL MODERATION");

            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "Message rejected by AI moderation"
            );
        }

        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Chat moderation is not configured"
            );
        }

        try {

            Map<?, ?> response = restClient.post()
                    .uri("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=" + apiKey)
                    .body(Map.of(
                            "system_instruction",
                            Map.of(
                                    "parts",
                                    List.of(
                                            Map.of(
                                                    "text",
                                                    "You are a strict cricket chat moderator. " +
                                                    "Return exactly one word: ALLOW or BLOCK. " +
                                                    "BLOCK insults, personal attacks, bullying, " +
                                                    "harassment, hate speech, threats, and sexual content. " +
                                                    "ALLOW normal cricket discussion and positive messages."
                                            )
                                    )
                            ),
                            "contents",
                            List.of(
                                    Map.of(
                                            "parts",
                                            List.of(
                                                    Map.of(
                                                            "text",
                                                            "Moderate this message:\n" + message
                                                    )
                                            )
                                    )
                            ),
                            "generationConfig",
                            Map.of(
                                    "temperature", 0,
                                    "maxOutputTokens", 5
                            )
                    ))
                    .retrieve()
                    .body(Map.class);

            if (response == null) {
                throw new IllegalStateException("Empty Gemini response");
            }

            List<?> candidates =
                    (List<?>) response.get("candidates");

            if (candidates == null || candidates.isEmpty()) {
                throw new IllegalStateException("No moderation result");
            }

            Map<?, ?> candidate = (Map<?, ?>) candidates.get(0);
            Map<?, ?> content = (Map<?, ?>) candidate.get("content");

            if (content == null) {
                throw new IllegalStateException("Missing content");
            }

            List<?> parts = (List<?>) content.get("parts");

            if (parts == null || parts.isEmpty()) {
                throw new IllegalStateException("Missing parts");
            }

            Map<?, ?> part = (Map<?, ?>) parts.get(0);

            String result = String.valueOf(part.get("text"))
                    .trim()
                    .toUpperCase();

            System.out.println("GEMINI MODERATION RESULT: " + result);

            if ("BLOCK".equals(result)) {
                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "Message rejected by AI moderation"
                );
            }

            if (!"ALLOW".equals(result)) {
                throw new IllegalStateException(
                        "Unexpected moderation response"
                );
            }

        } catch (ResponseStatusException e) {

            throw e;

        } catch (Exception e) {

            System.err.println("MODERATION ERROR: " + e.getMessage());

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI moderation is temporarily unavailable"
            );
        }
    }
}
