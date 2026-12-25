package ui;

import dao.StatistiqueDAO;
import java.awt.*;
import java.sql.SQLException;
import java.util.Map;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import model.Utilisateur;

public class TableauPanel extends Ecran {

    private final StatistiqueDAO dao = new StatistiqueDAO();
    private final JLabel[] compteurs = new JLabel[4];
    private final Graphiques.Courbe courbe = new Graphiques.Courbe();
    private final Graphiques.Barres parDifficulte = new Graphiques.Barres(false);
    private final Graphiques.Barres parTag = new Graphiques.Barres(true);
    private final Graphiques.Calendrier calendrier = new Graphiques.Calendrier();
    private final Graphiques.Verdicts verdicts = new Graphiques.Verdicts();

    public TableauPanel(FenetrePrincipale fenetre) {
        super(fenetre, "Tableau de bord");
        String[] noms = {"Rating actuel", "Rating maximal",
            "Problèmes résolus", "Soumissions acceptées"};
        JPanel haut = new JPanel(new GridLayout(1, 0, 14, 0));
        haut.setOpaque(false);
        for (int i = 0; i < noms.length; i++) {
            compteurs[i] = Style.texte("-", 26, Font.BOLD, Style.NUIT);
            JPanel k = new JPanel(new BorderLayout());
            k.setBackground(Color.WHITE);
            k.setBorder(new EmptyBorder(10, 16, 10, 16));
            k.add(compteurs[i], BorderLayout.CENTER);
            k.add(Style.texte(noms[i], 13, Font.PLAIN, Style.GRIS),
                    BorderLayout.SOUTH);
            haut.add(k);
        }
        JPanel grille = new JPanel(new GridLayout(2, 2, 14, 14));
        grille.setOpaque(false);
        grille.add(Style.carte("Évolution du rating", courbe));
        grille.add(Style.carte("Problèmes résolus par difficulté", parDifficulte));
        grille.add(Style.carte("Problèmes résolus par tag", parTag));
        JPanel bas = new JPanel(new GridLayout(2, 1, 0, 14));
        bas.setOpaque(false);
        bas.add(Style.carte("Activité des 26 dernières semaines", calendrier));
        bas.add(Style.carte("Verdicts", verdicts));
        grille.add(bas);
        composer(null, haut, grille);
    }

    @Override
    protected void charger() throws SQLException {
        Utilisateur u = utilisateur();
        Map<String, Integer> v = dao.verdicts(u.getId());
        int total = 0;
        for (int n : v.values()) total += n;
        compteurs[0].setText(u.getRatingActuel() == null ? "-" : "" + u.getRatingActuel());
        compteurs[1].setText(u.getRatingMax() == null ? "-" : "" + u.getRatingMax());
        compteurs[2].setText("" + dao.nbResolus(u.getId()));
        compteurs[3].setText(total == 0 ? "-"
                : Math.round(100.0 * v.getOrDefault("OK", 0) / total) + " %");
        courbe.setPoints(dao.historiqueRating(u.getId()));
        parDifficulte.setValeurs(dao.resolusParDifficulte(u.getId()));
        parTag.setValeurs(dao.resolusParTag(u.getId()));
        calendrier.setParJour(dao.soumissionsParJour(u.getId()));
        verdicts.setVerdicts(v);
    }
}
