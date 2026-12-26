
package com.krikbuzz.krikbuzz.match;

import com.krikbuzz.krikbuzz.prediction.PredictionScoringService;

import org.springframework.context.annotation.DependsOn;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.ThreadLocalRandom;

@Component
@DependsOn("cycleMigration")
public class BallSimulator {

    private final BallRepository ballRepository;
    private final MatchRepository matchRepository;
    private final MatchWebSocketHandler webSocketHandler;
    private final PredictionScoringService predictionScoringService;

    public BallSimulator(
            BallRepository ballRepository,
            MatchRepository matchRepository,
            MatchWebSocketHandler webSocketHandler,
            PredictionScoringService predictionScoringService) {

        this.ballRepository = ballRepository;
        this.matchRepository = matchRepository;
        this.webSocketHandler = webSocketHandler;
        this.predictionScoringService = predictionScoringService;
    }

    @Scheduled(fixedRate = 3000)
    @Transactional
    public void simulateBall() {

        Match match = matchRepository.findById("demo").orElse(null);

        if (match == null) {
            return;
        }

        if ("COMPLETED".equals(match.getStatus())) {
            startNextCycle(match);
            return;
        }

        if (!"LIVE".equals(match.getStatus())) {
            return;
        }

        boolean firstInningsComplete =
                match.getTeam1Balls() >= 120 ||
                match.getTeam1Wickets() >= 10;

        boolean secondInningsComplete =
                match.getTeam2Balls() >= 120 ||
                match.getTeam2Wickets() >= 10;

        if (secondInningsComplete) {
            completeMatch(match);
            return;
        }

        int innings = firstInningsComplete ? 2 : 1;

        int legalBalls = innings == 1
                ? match.getTeam1Balls()
                : match.getTeam2Balls();

        long seq = ballRepository
                .findTopByMatchIdOrderBySeqDesc("demo")
                .map(Ball::getSeq)
                .orElse(0L) + 1;

        int runs = ThreadLocalRandom.current().nextInt(0, 7);
        boolean wicket = ThreadLocalRandom.current().nextInt(10) == 0;

        Ball ball = new Ball();

        ball.setMatchId("demo");
        ball.setSeq(seq);
        ball.setCycleNumber(match.getCycleNumber());
        ball.setInnings(innings);
        ball.setOverNumber(legalBalls / 6);
        ball.setBallNumber((legalBalls % 6) + 1);
        ball.setRuns(runs);
        ball.setWicket(wicket);
        ball.setLegalDelivery(true);

        ball.setCommentary(
                "Delivery " +
                (legalBalls / 6) +
                "." +
                ((legalBalls % 6) + 1) +
                " - " +
                runs +
                " run(s)" +
                (wicket ? ", wicket!" : "")
        );

        ballRepository.save(ball);

        if (innings == 1) {
            match.setTeam1Runs(match.getTeam1Runs() + runs);
            match.setTeam1Balls(match.getTeam1Balls() + 1);

            if (wicket) {
                match.setTeam1Wickets(match.getTeam1Wickets() + 1);
            }
        } else {
            match.setTeam2Runs(match.getTeam2Runs() + runs);
            match.setTeam2Balls(match.getTeam2Balls() + 1);

            if (wicket) {
                match.setTeam2Wickets(match.getTeam2Wickets() + 1);
            }
        }

        matchRepository.save(match);

        if (ball.getBallNumber() == 6) {
            predictionScoringService.scoreOver(
                    "demo",
                    match.getCycleNumber(),
                    innings,
                    ball.getOverNumber() + 1
            );
        }

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        webSocketHandler.broadcast(ball);
                    }
                }
        );

        if (innings == 2 &&
                match.getTeam2Runs() > match.getTeam1Runs()) {
            completeMatch(match);
            return;
        }

        if (innings == 2 &&
                (match.getTeam2Balls() >= 120 ||
                 match.getTeam2Wickets() >= 10)) {
            completeMatch(match);
        }
    }

    private void startNextCycle(Match match) {

        match.setCycleNumber(match.getCycleNumber() + 1);

        match.setTeam1Runs(0);
        match.setTeam1Wickets(0);
        match.setTeam1Balls(0);

        match.setTeam2Runs(0);
        match.setTeam2Wickets(0);
        match.setTeam2Balls(0);

        match.setWinnerTeam(null);
        match.setResultMessage(null);
        match.setStatus("LIVE");

        matchRepository.save(match);
    }

    private void completeMatch(Match match) {

        if (match.getTeam1Runs() > match.getTeam2Runs()) {
            match.setWinnerTeam(match.getTeam1());
            match.setResultMessage(
                    match.getTeam1() + " won the match"
            );
        } else if (match.getTeam2Runs() > match.getTeam1Runs()) {
            match.setWinnerTeam(match.getTeam2());
            match.setResultMessage(
                    match.getTeam2() + " won the match"
            );
        } else {
            match.setWinnerTeam("TIE");
            match.setResultMessage("Match tied");
        }

        match.setStatus("COMPLETED");
        matchRepository.save(match);
    }
}
