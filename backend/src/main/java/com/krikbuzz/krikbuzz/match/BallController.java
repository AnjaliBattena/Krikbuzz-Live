package com.krikbuzz.krikbuzz.match;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches/{matchId}/balls")
public class BallController {

    private final BallRepository ballRepository;

    public BallController(BallRepository ballRepository) {
        this.ballRepository = ballRepository;
    }

    @GetMapping
    public Map<String, Object> getBalls(
            @PathVariable String matchId,
            @RequestParam(defaultValue = "0") long since) {

        List<Ball> balls =
                ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(
                        matchId, since);

        return Map.of("balls", balls);
    }
}