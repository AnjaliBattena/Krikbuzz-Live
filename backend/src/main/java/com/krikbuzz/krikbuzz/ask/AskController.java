
package com.krikbuzz.krikbuzz.ask;

import com.krikbuzz.krikbuzz.match.Match;
import com.krikbuzz.krikbuzz.match.MatchRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/matches/{matchId}/ask")
public class AskController {

    @Value("${GEMINI_API_KEY:}")
    private String apiKey;

    private final MatchRepository matchRepository;
    private final RestClient restClient = RestClient.create();

    public AskController(MatchRepository matchRepository) {
        this.matchRepository = matchRepository;
    }

    @PostMapping
    public Map<String, String> askMatch(
            @PathVariable String matchId,
            @RequestBody Map<String, String> request) {

        String question = request.get("question");

        if (question == null || question.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Question cannot be empty"
            );
        }

        if (question.length() > 300) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Question must be under 300 characters"
            );
        }

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Match not found"
                ));

        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI service is not configured"
            );
        }

        String prompt =
                "You are Krikbuzz cricket match assistant. " +
                "Answer briefly using only the following match data. " +
                "Do not invent statistics.\n" +
                "Team 1: " + match.getTeam1() + "\n" +
                "Team 1 score: " + match.getTeam1Runs() + "/" +
                match.getTeam1Wickets() + "\n" +
                "Team 2: " + match.getTeam2() + "\n" +
                "Team 2 score: " + match.getTeam2Runs() + "/" +
                match.getTeam2Wickets() + "\n" +
                "Question: " + question;

        try {
            Map<?, ?> response = restClient.post()
                    .uri("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=" + apiKey)
                    .body(Map.of(
                            "contents",
                            List.of(
                                    Map.of(
                                            "parts",
                                            List.of(
                                                    Map.of("text", prompt)
                                            )
                                    )
                            ),
                            "generationConfig",
                            Map.of(
                                    "temperature", 0.3,
                                    "maxOutputTokens", 150
                            )
                    ))
                    .retrieve()
                    .body(Map.class);

            List<?> candidates =
                    (List<?>) response.get("candidates");

            Map<?, ?> candidate = (Map<?, ?>) candidates.get(0);
            Map<?, ?> content = (Map<?, ?>) candidate.get("content");
            List<?> parts = (List<?>) content.get("parts");
            Map<?, ?> part = (Map<?, ?>) parts.get(0);

            String answer = String.valueOf(part.get("text")).trim();

            return Map.of("answer", answer);

        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI answer is temporarily unavailable"
            );
        }
    }
}
