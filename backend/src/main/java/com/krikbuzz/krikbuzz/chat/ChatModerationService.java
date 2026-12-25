
package com.krikbuzz.krikbuzz.chat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Service
public class ChatModerationService {

    @Value("${GEMINI_API_KEY:}")
    private String apiKey;

    private final RestClient restClient = RestClient.create();

    public void checkMessage(String message) {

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
                                                    "Classify user messages. " +
                                                    "Return exactly one word: ALLOW or BLOCK. " +
                                                    "BLOCK insults, personal attacks, bullying, " +
                                                    "harassment, hate speech, threats, and sexual content. " +
                                                    "ALLOW ordinary cricket discussion, friendly banter, " +
                                                    "and positive messages."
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
            List<?> parts = (List<?>) content.get("parts");
            Map<?, ?> part = (Map<?, ?>) parts.get(0);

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
