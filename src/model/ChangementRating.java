package model;

import java.time.LocalDateTime;

public class ChangementRating {

    private final int contestId;
    private final String nomContest;
    private final int classement;
    private final int ancien;
    private final int nouveau;
    private final LocalDateTime date;

    public ChangementRating(int contestId, String nomContest, int classement,
            int ancien, int nouveau, LocalDateTime date) {
        this.contestId = contestId;
        this.nomContest = nomContest;
        this.classement = classement;
        this.ancien = ancien;
        this.nouveau = nouveau;
        this.date = date;
    }

    public int getVariation() { return nouveau - ancien; }

    public int getContestId() { return contestId; }
    public String getNomContest() { return nomContest; }
    public int getClassement() { return classement; }
    public int getAncien() { return ancien; }
    public int getNouveau() { return nouveau; }
    public LocalDateTime getDate() { return date; }
}
