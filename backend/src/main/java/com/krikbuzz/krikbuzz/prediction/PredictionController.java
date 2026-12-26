
package com.krikbuzz.krikbuzz.prediction;

import com.krikbuzz.krikbuzz.match.Match;
import com.krikbuzz.krikbuzz.match.MatchRepository;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/matches/{matchId}/predictions")
public class PredictionController {

    private final PredictionRepository predictionRepository;
    private final MatchRepository matchRepository;

    public PredictionController(
            PredictionRepository predictionRepository,
            MatchRepository matchRepository) {
        this.predictionRepository = predictionRepository;
        this.matchRepository = matchRepository;
    }

    @PostMapping
    public Map<String, Object> submitPrediction(
            @PathVariable String matchId,
            @RequestBody PredictionRequest request,
            Principal principal) {

        if (principal == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Login required");
        }

        if (request.innings() < 1 || request.innings() > 2
                || request.over() < 1
                || request.bucket() == null
                || !request.bucket().matches("0-5|6-10|11\\+")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid prediction");
        }

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Match not found"));

        if (!"LIVE".equals(match.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Match is not live");
        }

        int legalBalls = request.innings() == 1
                ? match.getTeam1Balls()
                : match.getTeam2Balls();

        int completedOvers = legalBalls / 6;
        int ballsInOver = legalBalls % 6;
        int nextAvailableOver = completedOvers + 1;

        if (ballsInOver > 0) {
            nextAvailableOver++;
        }

        if (request.over() < nextAvailableOver) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Prediction is locked because this over has started");
        }

        int cycleNumber = match.getCycleNumber();

        if (predictionRepository
                .findByMatchIdAndUserEmailAndCycleNumberAndInningsAndOverNumber(
                        matchId,
                        principal.getName(),
                        cycleNumber,
                        request.innings(),
                        request.over()
                ).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You have already predicted this over");
        }

        Prediction prediction = new Prediction();
        prediction.setMatchId(matchId);
        prediction.setUserEmail(principal.getName());
        prediction.setCycleNumber(cycleNumber);
        prediction.setInnings(request.innings());
        prediction.setOverNumber(request.over());
        prediction.setBucket(request.bucket());

        predictionRepository.save(prediction);

        return Map.of(
                "message", "Prediction submitted successfully",
                "cycleNumber", cycleNumber,
                "innings", prediction.getInnings(),
                "over", prediction.getOverNumber(),
                "bucket", prediction.getBucket()
        );
    }

    @GetMapping("/leaderboard")
    public List<Map<String, Object>> getLeaderboard(
            @PathVariable String matchId) {

        if (!matchRepository.existsById(matchId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Match not found");
        }

        List<Prediction> predictions =
                predictionRepository.findByMatchIdOrderByCreatedAtAsc(matchId);

        Map<String, Integer> scores = predictions.stream()
                .collect(Collectors.groupingBy(
                        Prediction::getUserEmail,
                        Collectors.summingInt(Prediction::getPoints)
                ));

        List<Map<String, Object>> leaderboard = new ArrayList<>();

        scores.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(entry -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("email", entry.getKey());
                    row.put("points", entry.getValue());
                    leaderboard.add(row);
                });

        for (int i = 0; i < leaderboard.size(); i++) {
            leaderboard.get(i).put("rank", i + 1);
        }

        return leaderboard;
    }

    public record PredictionRequest(
            int innings,
            int over,
            String bucket) {
    }
}
