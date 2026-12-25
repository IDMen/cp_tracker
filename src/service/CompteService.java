package service;

import dao.SynchroDAO;
import dao.UtilisateurDAO;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.sql.SQLException;
import model.DonneesCodeforces;
import model.Utilisateur;

public class CompteService {
    private final CodeforcesService codeforces = new CodeforcesService();
    private final UtilisateurDAO utilisateurs = new UtilisateurDAO();

    public String inscrire(String handle, String email, String motDePasse)
            throws IOException, InterruptedException, SQLException, GeneralSecurityException {
        CodeforcesService.HandleVerifie verifie = codeforces.verifierHandle(handle.trim());
        if (!utilisateurs.inscrire(verifie, email, motDePasse)) {
            throw new SQLException("Le compte n'a pas été créé.");
        }
        return verifie.valeur();
    }

    public void synchroniser(Utilisateur u, String premierHandle)
            throws IOException, InterruptedException, SQLException {
        String handle = u.aUnHandle() ? u.getHandleCf() : premierHandle.trim();
        DonneesCodeforces donnees = codeforces.charger(handle);
        new SynchroDAO().enregistrer(u.getId(), donnees);
    }
}
