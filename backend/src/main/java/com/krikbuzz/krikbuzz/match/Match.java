
package com.krikbuzz.krikbuzz.match;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "matches")
public class Match {

    @Id
    private String id;

    private String team1;
    private String team2;
    private String status = "LIVE";

    private int team1Runs;
    private int team1Wickets;
    private int team1Balls;

    private int team2Runs;
    private int team2Wickets;
    private int team2Balls;

    private String winnerTeam;
    private String resultMessage;

    private LocalDateTime createdAt = LocalDateTime.now();

    public Match() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTeam1() {
        return team1;
    }

    public void setTeam1(String team1) {
        this.team1 = team1;
    }

    public String getTeam2() {
        return team2;
    }

    public void setTeam2(String team2) {
        this.team2 = team2;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getTeam1Runs() {
        return team1Runs;
    }

    public void setTeam1Runs(int team1Runs) {
        this.team1Runs = team1Runs;
    }

    public int getTeam1Wickets() {
        return team1Wickets;
    }

    public void setTeam1Wickets(int team1Wickets) {
        this.team1Wickets = team1Wickets;
    }

    public int getTeam1Balls() {
        return team1Balls;
    }

    public void setTeam1Balls(int team1Balls) {
        this.team1Balls = team1Balls;
    }

    public int getTeam2Runs() {
        return team2Runs;
    }

    public void setTeam2Runs(int team2Runs) {
        this.team2Runs = team2Runs;
    }

    public int getTeam2Wickets() {
        return team2Wickets;
    }

    public void setTeam2Wickets(int team2Wickets) {
        this.team2Wickets = team2Wickets;
    }

    public int getTeam2Balls() {
        return team2Balls;
    }

    public void setTeam2Balls(int team2Balls) {
        this.team2Balls = team2Balls;
    }

    public String getWinnerTeam() {
        return winnerTeam;
    }

    public void setWinnerTeam(String winnerTeam) {
        this.winnerTeam = winnerTeam;
    }

    public String getResultMessage() {
        return resultMessage;
    }

    public void setResultMessage(String resultMessage) {
        this.resultMessage = resultMessage;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
