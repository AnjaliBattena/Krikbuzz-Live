package com.krikbuzz.krikbuzz.match;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class MatchInitializer implements CommandLineRunner {

    private final MatchRepository matchRepository;

    public MatchInitializer(MatchRepository matchRepository) {
        this.matchRepository = matchRepository;
    }

    @Override
    public void run(String... args) {

        if (!matchRepository.existsById("demo")) {

            Match match = new Match();

            match.setId("demo");
            match.setTeam1("India");
            match.setTeam2("Australia");
            match.setStatus("LIVE");

            matchRepository.save(match);
        }
    }
}