package ui;

import dao.StatistiqueDAO;
import java.awt.*;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import model.*;

public class ProfilPanel extends Ecran {

    private final JLabel lblHandle = Style.texte("", 22, Font.BOLD, Color.BLACK);
    private final JLabel lblResume = Style.texte("", 14, Font.PLAIN, Style.GRIS);
    private final DefaultTableModel contests = Style.modele("Contest", "Date",
            "Classement", "Avant", "Après", "Variation");
    private final DefaultTableModel soumissions = Style.modele("Problème",
            "Date", "Langage", "Verdict");

    public ProfilPanel(FenetrePrincipale fenetre) {
        super(fenetre, "Profil Codeforces");
        JPanel tables = new JPanel(new GridLayout(2, 1, 0, 14));
        tables.setOpaque(false);
        tables.add(Style.carte("Historique des contests",
                Style.defiler(Style.tableau(contests))));
        tables.add(Style.carte("Dernières soumissions",
                Style.defiler(Style.tableau(soumissions))));
        composer(lblHandle, lblResume, tables);
    }

    static void afficherHandle(JLabel label, Utilisateur u) {
        String handle = u.aUnHandle() ? u.getHandleCf() : "Compte non lié";
        afficherHandle(label, handle, u.getRatingActuel());
    }

    static void afficherHandle(JLabel label, String handle, Integer rating) {
        label.setText(handle);
        if (rating == null) label.setForeground(Color.BLACK);
        else if (rating < 1200) label.setForeground(Color.GRAY);
        else if (rating < 1400) label.setForeground(new Color(0x008000));
        else if (rating < 1600) label.setForeground(new Color(0x03A89E));
        else if (rating < 1900) label.setForeground(Color.BLUE);
        else if (rating < 2100) label.setForeground(new Color(0xAA00AA));
        else if (rating < 2400) label.setForeground(new Color(0xFF8C00));
        else {
            label.setForeground(Color.RED);
            if (rating >= 3000 && !handle.isEmpty()) {
                label.setText("<html><font color='#000000'>" + handle.charAt(0)
                        + "</font>" + handle.substring(1) + "</html>");
            }
        }
    }

    @Override
    protected void charger() throws SQLException {
        Utilisateur u = utilisateur();
        StatistiqueDAO dao = new StatistiqueDAO();
        afficherHandle(lblHandle, u);
        lblResume.setText(!u.aUnHandle()
                ? "Aucun compte lié. Liez votre handle à la prochaine connexion."
                : u.getRatingActuel() == null
                ? "Compte non classé. Problèmes résolus : " + dao.nbResolus(u.getId())
                : "Rang : " + u.getRang() + ". Rating : " + u.getRatingActuel()
                + ". Maximum : " + u.getRatingMax()
                + ". Problèmes résolus : " + dao.nbResolus(u.getId()));

        contests.setRowCount(0);
        List<ChangementRating> h = dao.historiqueRating(u.getId());
        Collections.reverse(h);                    // le plus récent en premier
        for (ChangementRating c : h) {
            contests.addRow(new Object[]{c.getNomContest(),
                c.getDate().format(Style.DATE), c.getClassement(),
                c.getAncien(), c.getNouveau(),
                (c.getVariation() > 0 ? "+" : "") + c.getVariation()});
        }
        soumissions.setRowCount(0);
        for (Soumission s : dao.dernieresSoumissions(u.getId(), 50)) {
            soumissions.addRow(new Object[]{s.getProbleme().getTitre(),
                s.getDate().format(Style.DATE), s.getLangage(),
                s.getVerdictAffiche()});
        }
    }
}
