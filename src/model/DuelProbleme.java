package model;

public record DuelProbleme(String lettre, int concours, String indice, String titre,
        int difficulte, Suivi moi, Suivi autre) {

    public record Suivi(int tentatives, long resolution) {
        public String statut() {
            if (resolution > 0) return "Résolu";
            return tentatives > 0 ? "Tenté" : "Non tenté";
        }
    }

    public String lien() {
        return "https://codeforces.com/problemset/problem/" + concours + "/" + indice;
    }
}
