package model;

import java.util.ArrayList;
import java.util.List;

public class Probleme {

    public static final String[] PLATEFORMES =
        {"Codeforces", "CodeChef", "AtCoder", "CSES", "LeetCode"};

    private int id;
    private String plateforme;
    private String code;            // exemple : 4A
    private String titre;
    private String lien;
    private Integer difficulte;     // null si elle est inconnue
    private String difficulteTexte;
    private List<String> tags = new ArrayList<>();

    public Probleme(int id, String plateforme, String code, String titre,
            String lien, Integer difficulte) {
        this.id = id;
        this.plateforme = plateforme;
        this.code = code;
        this.titre = titre;
        this.lien = lien;
        this.difficulte = sansDifficulte() ? null : difficulte;
    }

    public String getDifficulteTexte() { return difficulteTexte; }
    public void setDifficulteTexte(String valeur) { difficulteTexte = sansDifficulte() ? null : valeur; }
    public boolean sansDifficulte() {
        return "AtCoder".equals(plateforme) || "CSES".equals(plateforme);
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getPlateforme() { return plateforme; }
    public String getCode() { return code; }
    public String getTitre() { return titre; }
    public String getLien() { return lien; }
    public Integer getDifficulte() { return difficulte; }
    public List<String> getTags() { return tags; }

    public String getDifficulteAffichee() {
        if (difficulteTexte != null && !difficulteTexte.isBlank()) return difficulteTexte;
        return difficulte == null ? "-" : difficulte.toString();
    }
}
