package model;

public record ProblemeEntrainement(int id, String lettre, int concours, String indice,
        String titre, int difficulte, String tags, int tentatives, long resolution) {

    public String lien() {
        return "https://codeforces.com/problemset/problem/" + concours + "/" + indice;
    }

    public String statut() {
        if (resolution > 0) return "Résolu";
        return tentatives > 0 ? "Tenté" : "Non tenté";
    }
}
