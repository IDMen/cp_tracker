package model;

// Un problème dans la liste personnelle d'un utilisateur
public class ElementListe {

    private final int id;
    private final Probleme probleme;
    private Statut statut;
    private String remarque;

    public ElementListe(int id, Probleme probleme, Statut statut,
            String remarque) {
        this.id = id;
        this.probleme = probleme;
        this.statut = statut;
        this.remarque = remarque;
    }

    // Règle métier : un problème résolu ne revient pas « à faire »
    public boolean peutPasserA(Statut nouveau) {
        return !(statut == Statut.RESOLU && nouveau == Statut.A_FAIRE);
    }

    public int getId() { return id; }
    public Probleme getProbleme() { return probleme; }
    public Statut getStatut() { return statut; }
    public void setStatut(Statut statut) { this.statut = statut; }
    public String getRemarque() { return remarque; }
    public void setRemarque(String remarque) { this.remarque = remarque; }
}
