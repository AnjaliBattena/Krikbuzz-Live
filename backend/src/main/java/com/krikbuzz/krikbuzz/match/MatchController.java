
package com.krikbuzz.krikbuzz.match;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchRepository matchRepository;

    public MatchController(MatchRepository matchRepository) {
        this.matchRepository = matchRepository;
    }

    @GetMapping
    public List<Match> getMatches() {
        return matchRepository.findAll();
    }

    @PutMapping("/{id}/result")
    public Match updateMatchResult(
            @PathVariable String id,
            Authentication authentication) {

        if (authentication == null ||
                authentication.getAuthorities().stream()
                        .noneMatch(authority ->
                                authority.getAuthority().equals("ROLE_ADMIN"))) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Admin access required"
            );
        }

        Match match = matchRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Match not found"
                ));

        if (!"COMPLETED".equals(match.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Match is not completed"
            );
        }

        int team1Runs = match.getTeam1Runs();
        int team2Runs = match.getTeam2Runs();

        if (team2Runs > team1Runs) {

            match.setWinnerTeam(match.getTeam2());

            int wicketsRemaining = 10 - match.getTeam2Wickets();

            match.setResultMessage(
                    match.getTeam2() + " won by " +
                    wicketsRemaining + " wickets"
            );

        } else if (team1Runs > team2Runs) {

            match.setWinnerTeam(match.getTeam1());

            int runDifference = team1Runs - team2Runs;

            match.setResultMessage(
                    match.getTeam1() + " won by " +
                    runDifference + " runs"
            );

        } else {

            match.setWinnerTeam(null);
            match.setResultMessage("Match tied");
        }

        return matchRepository.save(match);
    }
}
