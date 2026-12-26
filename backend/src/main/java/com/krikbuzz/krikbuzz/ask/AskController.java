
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

        String team1Score = match.getTeam1() + ": "
                + match.getTeam1Runs() + "/"
                + match.getTeam1Wickets();

        String team2Score = match.getTeam2() + ": "
                + match.getTeam2Runs() + "/"
                + match.getTeam2Wickets();

        String scoreSummary = "Current Match Score\n"
                + team1Score + "\n"
                + team2Score;

        String lowerQuestion = question.toLowerCase();

        if (lowerQuestion.contains("score")
                || lowerQuestion.contains("leading")
                || lowerQuestion.contains("lead")
                || lowerQuestion.contains("winning")
                || lowerQuestion.contains("winner")) {

            String result;

            if (match.getTeam1Runs() > match.getTeam2Runs()) {
                result = match.getTeam1() + " is currently ahead on runs.";
            } else if (match.getTeam2Runs() > match.getTeam1Runs()) {
                result = match.getTeam2() + " is currently ahead on runs.";
            } else {
                result = "Both teams currently have equal runs.";
            }

            return Map.of(
                    "answer",
                    scoreSummary + "\n\n" + result
            );
        }

        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI service is not configured"
            );
        }

        String prompt =
                "You are Krikbuzz cricket match assistant. "
                + "Answer the user's cricket question briefly. "
                + "Use only the supplied match information. "
                + "Never invent statistics or facts. "
                + "Do not mention numerical scores, wickets, overs, "
                + "or run rates in your answer. "
                + "The application will display the verified score separately.\n"
                + scoreSummary + "\n"
                + "Question: " + question;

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

            return Map.of(
                    "answer",
                    scoreSummary + "\n\n" + answer
            );

        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI answer is temporarily unavailable"
            );
        }
    }
}
