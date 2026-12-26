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
            "loser"
    );

    public void checkMessage(String message) {

        if (message == null || message.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Message cannot be empty"
            );
        }

        String normalized = message.toLowerCase().trim();

        boolean containsBlockedWord = BLOCKED_WORDS.stream()
                .anyMatch(word ->
                        normalized.matches(
                                "(?s).*\\b" + word + "\\b.*"
                        )
                );

        if (containsBlockedWord || normalized.contains("shut up")) {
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
                    .uri("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" + apiKey)
                    .body(Map.of(
                            "system_instruction",
                            Map.of(
                                    "parts",
                                    List.of(
                                            Map.of(
                                                    "text",
                                                    "You are a strict cricket chat moderator. " +
                                                    "Classify the user's message. " +
                                                    "Return exactly one word: ALLOW or BLOCK. " +
                                                    "BLOCK insults, personal attacks, bullying, " +
                                                    "harassment, hate speech, threats, " +
                                                    "and sexual content. " +
                                                    "ALLOW ordinary cricket discussion, " +
                                                    "friendly banter, and positive messages."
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
                throw new IllegalStateException(
                        "Empty Gemini response"
                );
            }

            List<?> candidates =
                    (List<?>) response.get("candidates");

            if (candidates == null || candidates.isEmpty()) {
                throw new IllegalStateException(
                        "No moderation result"
                );
            }

            Map<?, ?> candidate =
                    (Map<?, ?>) candidates.get(0);

            Map<?, ?> content =
                    (Map<?, ?>) candidate.get("content");

            if (content == null) {
                throw new IllegalStateException(
                        "Missing moderation content"
                );
            }

            List<?> parts =
                    (List<?>) content.get("parts");

            if (parts == null || parts.isEmpty()) {
                throw new IllegalStateException(
                        "Missing moderation result"
                );
            }

            Map<?, ?> part =
                    (Map<?, ?>) parts.get(0);

            String result = String.valueOf(part.get("text"))
                    .trim()
                    .toUpperCase();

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

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI moderation is temporarily unavailable"
            );
        }
    }
}