
package com.krikbuzz.krikbuzz.prediction;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "predictions",
    uniqueConstraints = {
        @UniqueConstraint(
            columnNames = {
                "match_id",
                "user_email",
                "cycle_number",
                "innings",
                "over_number"
            }
        )
    }
)
public class Prediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String matchId;
    private String userEmail;

    @Column(name = "cycle_number")
    private int cycleNumber = 1;

    private int innings;
    private int overNumber;
    private String bucket;

    private int points = 0;
    private boolean scored = false;

    private LocalDateTime createdAt = LocalDateTime.now();

    public Prediction() {}

    public Long getId() { return id; }

    public String getMatchId() { return matchId; }
    public void setMatchId(String matchId) { this.matchId = matchId; }

    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }

    public int getCycleNumber() { return cycleNumber; }
    public void setCycleNumber(int cycleNumber) { this.cycleNumber = cycleNumber; }

    public int getInnings() { return innings; }
    public void setInnings(int innings) { this.innings = innings; }

    public int getOverNumber() { return overNumber; }
    public void setOverNumber(int overNumber) { this.overNumber = overNumber; }

    public String getBucket() { return bucket; }
    public void setBucket(String bucket) { this.bucket = bucket; }

    public int getPoints() { return points; }
    public void setPoints(int points) { this.points = points; }

    public boolean isScored() { return scored; }
    public void setScored(boolean scored) { this.scored = scored; }

    public LocalDateTime getCreatedAt() { return createdAt; }
}
