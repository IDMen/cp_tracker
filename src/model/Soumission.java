package model;

import java.time.LocalDateTime;

public class Soumission {

    private final long idCodeforces;
    private final Probleme probleme;
    private final String verdict;
    private final String langage;
    private final LocalDateTime date;

    public Soumission(long idCodeforces, Probleme probleme, String verdict,
            String langage, LocalDateTime date) {
        this.idCodeforces = idCodeforces;
        this.probleme = probleme;
        this.verdict = verdict;
        this.langage = langage;
        this.date = date;
    }

    // L'API Codeforces écrit OK pour « Accepted »
    public boolean estAcceptee() {
        return "OK".equals(verdict);
    }

    public String getVerdictAffiche() {
        return verdictLisible(verdict);
    }

    public static String verdictLisible(String v) {
        switch (v) {
            case "OK": return "Accepted";
            case "WRONG_ANSWER": return "Wrong Answer";
            case "TIME_LIMIT_EXCEEDED": return "Time Limit";
            case "MEMORY_LIMIT_EXCEEDED": return "Memory Limit";
            case "RUNTIME_ERROR": return "Runtime Error";
            case "COMPILATION_ERROR": return "Compilation Error";
            default: return v;
        }
    }

    public long getIdCodeforces() { return idCodeforces; }
    public Probleme getProbleme() { return probleme; }
    public String getVerdict() { return verdict; }
    public String getLangage() { return langage; }
    public LocalDateTime getDate() { return date; }
}
