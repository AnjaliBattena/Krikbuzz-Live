
package com.krikbuzz.krikbuzz.prediction;

import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/matches/{matchId}/leaderboard")
public class LeaderboardController {

    private final PredictionRepository predictionRepository;

    public LeaderboardController(
            PredictionRepository predictionRepository) {
        this.predictionRepository = predictionRepository;
    }

    @GetMapping
    public List<LeaderboardEntry> getLeaderboard(
            @PathVariable String matchId) {

        List<Prediction> predictions =
                predictionRepository.findByMatchIdOrderByCreatedAtAsc(
                        matchId
                );

        Map<String, Integer> scores = predictions.stream()
                .collect(Collectors.groupingBy(
                        Prediction::getUserEmail,
                        Collectors.summingInt(Prediction::getPoints)
                ));

        List<LeaderboardEntry> leaderboard = new ArrayList<>();

        scores.forEach((email, points) ->
                leaderboard.add(new LeaderboardEntry(email, points))
        );

        leaderboard.sort(
                Comparator.comparingInt(LeaderboardEntry::points)
                        .reversed()
        );

        List<LeaderboardEntry> ranked = new ArrayList<>();

        for (int i = 0; i < leaderboard.size(); i++) {
            LeaderboardEntry entry = leaderboard.get(i);

            ranked.add(new LeaderboardEntry(
                    entry.email(),
                    entry.points(),
                    i + 1
            ));
        }

        return ranked;
    }

    public record LeaderboardEntry(
            String email,
            int points,
            int rank
    ) {
        public LeaderboardEntry(String email, int points) {
            this(email, points, 0);
        }
    }
}
