package model;

// Résultat d'un utilisateur à un contest (null = pas encore saisi)
public class Participation {

    private final Contest contest;
    private final Integer classement;
    private final Integer nbResolus;
    private final Integer nbProblemes;
    private final String remarque;

    public Participation(Contest contest, Integer classement,
            Integer nbResolus, Integer nbProblemes, String remarque) {
        this.contest = contest;
        this.classement = classement;
        this.nbResolus = nbResolus;
        this.nbProblemes = nbProblemes;
        this.remarque = remarque;
    }

    public double getTauxReussite() {
        if (nbResolus == null || nbProblemes == null || nbProblemes == 0) {
            return 0;
        }
        return 100.0 * nbResolus / nbProblemes;
    }

    public Contest getContest() { return contest; }
    public Integer getClassement() { return classement; }
    public Integer getNbResolus() { return nbResolus; }
    public Integer getNbProblemes() { return nbProblemes; }
    public String getRemarque() { return remarque; }
}
