package model;

public class Utilisateur {

    private int id;
    private String nomUtilisateur;
    private String email;
    private String handleCf;
    private Integer ratingActuel;   // null si le compte n'est pas classé
    private Integer ratingMax;
    private String rang;

    public Utilisateur(int id, String nomUtilisateur, String email,
            String handleCf, Integer ratingActuel, Integer ratingMax,
            String rang) {
        this.id = id;
        this.nomUtilisateur = nomUtilisateur;
        this.email = email;
        this.handleCf = handleCf;
        this.ratingActuel = ratingActuel;
        this.ratingMax = ratingMax;
        this.rang = rang;
    }

    public boolean aUnHandle() {
        return handleCf != null && !handleCf.isEmpty();
    }

    public int getId() { return id; }
    public String getNomUtilisateur() { return nomUtilisateur; }
    public String getEmail() { return email; }
    public String getHandleCf() { return handleCf; }
    public Integer getRatingActuel() { return ratingActuel; }
    public Integer getRatingMax() { return ratingMax; }
    public String getRang() { return rang; }
}
