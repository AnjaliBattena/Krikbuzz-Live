
package com.krikbuzz.krikbuzz.prediction;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {

    Optional<Prediction> findByMatchIdAndUserEmailAndCycleNumberAndInningsAndOverNumber(
            String matchId,
            String userEmail,
            int cycleNumber,
            int innings,
            int overNumber
    );

    List<Prediction> findByMatchIdOrderByCreatedAtAsc(String matchId);

    List<Prediction> findByMatchIdAndCycleNumberAndInningsAndOverNumber(
            String matchId,
            int cycleNumber,
            int innings,
            int overNumber
    );

    List<Prediction> findByMatchIdAndScoredFalse(String matchId);

    Optional<Prediction> findByMatchIdAndUserEmailAndInningsAndOverNumber(
            String matchId,
            String userEmail,
            int innings,
            int overNumber
    );

    List<Prediction> findByMatchIdAndInningsAndOverNumber(
            String matchId,
            int innings,
            int overNumber
    );
}
