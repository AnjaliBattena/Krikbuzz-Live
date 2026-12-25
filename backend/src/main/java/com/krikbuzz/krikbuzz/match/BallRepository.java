
package com.krikbuzz.krikbuzz.match;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BallRepository extends JpaRepository<Ball, Long> {

    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(
            String matchId,
            long seq
    );

    long countByMatchId(String matchId);

    List<Ball> findByMatchIdAndInningsAndOverNumberOrderBySeqAsc(
            String matchId,
            int innings,
            int overNumber
    );
}
