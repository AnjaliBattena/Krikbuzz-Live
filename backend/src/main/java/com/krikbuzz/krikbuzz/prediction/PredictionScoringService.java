
package com.krikbuzz.krikbuzz.prediction;

import com.krikbuzz.krikbuzz.match.Ball;
import com.krikbuzz.krikbuzz.match.BallRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PredictionScoringService {

    private final PredictionRepository predictionRepository;
    private final BallRepository ballRepository;

    public PredictionScoringService(
            PredictionRepository predictionRepository,
            BallRepository ballRepository) {
        this.predictionRepository = predictionRepository;
        this.ballRepository = ballRepository;
    }

    @Transactional
    public void scoreOver(
            String matchId,
            int cycleNumber,
            int innings,
            int overNumber) {

        List<Ball> balls =
                ballRepository
                        .findByMatchIdAndCycleNumberAndInningsAndOverNumberOrderBySeqAsc(
                                matchId,
                                cycleNumber,
                                innings,
                                overNumber - 1
                        );

        long legalBalls = balls.stream()
                .filter(Ball::isLegalDelivery)
                .count();

        if (legalBalls < 6) {
            return;
        }

        int totalRuns = balls.stream()
                .mapToInt(Ball::getRuns)
                .sum();

        String actualBucket = getBucket(totalRuns);
        int actualIndex = getBucketIndex(actualBucket);

        List<Prediction> predictions =
                predictionRepository
                        .findByMatchIdAndCycleNumberAndInningsAndOverNumber(
                                matchId,
                                cycleNumber,
                                innings,
                                overNumber
                        );

        for (Prediction prediction : predictions) {

            if (prediction.isScored()) {
                continue;
            }

            int predictedIndex =
                    getBucketIndex(prediction.getBucket());

            int points = 0;

            if (predictedIndex == actualIndex) {
                points = 10;
            } else if (Math.abs(predictedIndex - actualIndex) == 1) {
                points = 3;
            }

            prediction.setPoints(points);
            prediction.setScored(true);

            predictionRepository.save(prediction);
        }
    }

    private String getBucket(int runs) {
        if (runs <= 5) {
            return "0-5";
        }

        if (runs <= 10) {
            return "6-10";
        }

        return "11+";
    }

    private int getBucketIndex(String bucket) {
        return switch (bucket) {
            case "0-5" -> 0;
            case "6-10" -> 1;
            case "11+" -> 2;
            default -> -1;
        };
    }
}
