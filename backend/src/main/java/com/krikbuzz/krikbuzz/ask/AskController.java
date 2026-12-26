
package com.krikbuzz.krikbuzz.ask;

import com.krikbuzz.krikbuzz.match.Match;
import com.krikbuzz.krikbuzz.match.MatchRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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

        String snapshotTime = LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm:ss a")
        );

        boolean firstInningsComplete =
                match.getTeam1Balls() >= 120 ||
                match.getTeam1Wickets() >= 10;

        boolean secondInningsComplete =
                match.getTeam2Balls() >= 120 ||
                match.getTeam2Wickets() >= 10;

        String currentInnings;

        if (!firstInningsComplete) {
            currentInnings = "First innings";
        } else if (!secondInningsComplete) {
            currentInnings = "Second innings";
        } else {
            currentInnings = "Both innings completed";
        }

        String team1Overs = formatOvers(match.getTeam1Balls());
        String team2Overs = formatOvers(match.getTeam2Balls());

        StringBuilder matchContext = new StringBuilder();

        matchContext.append("Score snapshot captured at: ")
                .append(snapshotTime)
                .append("\n");

        matchContext.append("Match: ")
                .append(match.getTeam1())
                .append(" vs ")
                .append(match.getTeam2())
                .append("\n");

        matchContext.append("Match Status: ")
                .append(match.getStatus())
                .append("\n");

        matchContext.append("Current Innings: ")
                .append(currentInnings)
                .append("\n");

        matchContext.append(match.getTeam1())
                .append(": ")
                .append(match.getTeam1Runs())
                .append("/")
                .append(match.getTeam1Wickets())
                .append(" in ")
                .append(team1Overs)
                .append(" overs\n");

        matchContext.append(match.getTeam2())
                .append(": ")
                .append(match.getTeam2Runs())
                .append("/")
                .append(match.getTeam2Wickets())
                .append(" in ")
                .append(team2Overs)
                .append(" overs\n");

        if (firstInningsComplete && !secondInningsComplete) {

            int target = match.getTeam1Runs() + 1;
            int runsNeeded = Math.max(
                    0,
                    target - match.getTeam2Runs()
            );

            int ballsRemaining = Math.max(
                    0,
                    120 - match.getTeam2Balls()
            );

            matchContext.append("Target: ")
                    .append(target)
                    .append("\n");

            matchContext.append("Runs needed: ")
                    .append(runsNeeded)
                    .append("\n");

            matchContext.append("Balls remaining: ")
                    .append(ballsRemaining)
                    .append("\n");
        }

        matchContext.append(
                "Note: This is a simulated demo match, not verified real-world live cricket data."
        );

        String lowerQuestion = question.toLowerCase();

        if (lowerQuestion.contains("score")
                || lowerQuestion.contains("leading")
                || lowerQuestion.contains("lead")
                || lowerQuestion.contains("winning")
                || lowerQuestion.contains("winner")) {

            String result;

            if (match.getTeam1Runs() > match.getTeam2Runs()) {
                result = match.getTeam1() + " currently has more runs.";
            } else if (match.getTeam2Runs() > match.getTeam1Runs()) {
                result = match.getTeam2() + " currently has more runs.";
            } else {
                result = "Both teams currently have equal runs.";
            }

            return Map.of(
                    "answer",
                    matchContext + "\n\n" + result
            );
        }

        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI service is not configured"
            );
        }

        String prompt =
                "You are Krikbuzz, a cricket match assistant. "
                + "Answer the user's question clearly and briefly. "
                + "Use only the supplied match information. "
                + "Use the supplied scores, overs, innings and target accurately. "
                + "Never invent player names, player statistics, match events or records. "
                + "If the requested information is not supplied, say it is unavailable. "
                + "Clearly identify this as a simulated demo match when relevant.\n\n"
                + "MATCH INFORMATION:\n"
                + matchContext
                + "\n\nUSER QUESTION: "
                + question;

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
                                    "maxOutputTokens", 200
                            )
                    ))
                    .retrieve()
                    .body(Map.class);

            List<?> candidates =
                    (List<?>) response.get("candidates");

            if (candidates == null || candidates.isEmpty()) {
                throw new IllegalStateException("No AI response received");
            }

            Map<?, ?> candidate = (Map<?, ?>) candidates.get(0);
            Map<?, ?> content = (Map<?, ?>) candidate.get("content");
            List<?> parts = (List<?>) content.get("parts");

            if (parts == null || parts.isEmpty()) {
                throw new IllegalStateException("AI response was empty");
            }

            Map<?, ?> part = (Map<?, ?>) parts.get(0);

            String answer = String.valueOf(part.get("text")).trim();

            return Map.of(
                    "answer",
                    matchContext + "\n\nAI Answer:\n" + answer
            );

        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI answer is temporarily unavailable"
            );
        }
    }

    private String formatOvers(int balls) {
        return (balls / 6) + "." + (balls % 6);
    }
}
