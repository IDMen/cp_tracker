package ui;

import dao.ListeDAO;
import dao.ProblemeDAO;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.net.URI;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import model.Probleme;
import model.Utilisateur;
import service.CodeforcesService;
import service.RecommandationService;
import util.Messages;

public class RecommandationPanel extends Ecran {

    private final DefaultTableModel modele = Style.modele("Problème",
            "Plateforme", "Difficulté", "Tag à travailler", "Lien");
    private final JTable table = Style.tableau(modele);
    private final JLabel lblZone = Style.texte("", 14, Font.PLAIN, Style.GRIS);
    private final JButton btnImporter =
            Style.bouton("Charger des exercices Codeforces", Style.GRIS);
    private List<Probleme> problemes = new ArrayList<>();

    public RecommandationPanel(FenetrePrincipale fenetre) {
        super(fenetre, "Recommandations");
        JButton btnAjouter = Style.bouton("Ajouter à ma liste", Style.BLEU);
        btnAjouter.addActionListener(e -> ajouter());
        btnImporter.addActionListener(e -> importer());
        activerLiens();
        composer(Style.barre(btnImporter, btnAjouter), lblZone,
                Style.carte("Suggestions pour vous", Style.defiler(table)));
    }

    private void activerLiens() {
        int colonne = table.getColumn("Lien").getModelIndex();
        table.getColumn("Lien").setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valeur,
                    boolean choisi, boolean focus, int ligne, int col) {
                super.getTableCellRendererComponent(t, valeur, choisi, focus, ligne, col);
                setText("<html><u>Ouvrir le problème</u></html>");
                setToolTipText((String) valeur);
                if (!choisi) setForeground(Style.BLEU);
                return this;
            }
        });
        MouseAdapter souris = new MouseAdapter() {
            private boolean surLien(MouseEvent e) {
                return table.rowAtPoint(e.getPoint()) >= 0
                        && table.columnAtPoint(e.getPoint()) == colonne;
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                table.setCursor(surLien(e) ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                        : Cursor.getDefaultCursor());
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (!surLien(e) || !SwingUtilities.isLeftMouseButton(e) || e.getClickCount() != 1) return;
                int ligne = table.rowAtPoint(e.getPoint());
                String lien = (String) table.getValueAt(ligne, colonne);
                try {
                    URI uri = URI.create(lien.trim());
                    if (uri.getHost() == null || !("https".equalsIgnoreCase(uri.getScheme())
                            || "http".equalsIgnoreCase(uri.getScheme()))) {
                        throw new IllegalArgumentException();
                    }
                    ouvrirLien(uri);
                } catch (IllegalArgumentException ex) {
                    Style.erreur(table, "Le lien du problème est invalide.");
                } catch (IOException | UnsupportedOperationException | SecurityException ex) {
                    Style.erreur(table, "Impossible d'ouvrir le navigateur.\n" + lien);
                }
            }
        };
        table.addMouseListener(souris);
        table.addMouseMotionListener(souris);
    }

    void ouvrirLien(URI uri) throws IOException {
        Desktop.getDesktop().browse(uri);
    }

    @Override
    protected void charger() throws SQLException {
        Utilisateur u = utilisateur();
        lblZone.setText("Votre rating : "
                + (u.getRatingActuel() == null ? "aucun" : u.getRatingActuel())
                + ". Zone conseillée : " + RecommandationService.min(u) + " à "
                + RecommandationService.max(u)
                + ". Les tags les moins travaillés passent en premier.");
        problemes = new RecommandationService().recommander(u);
        modele.setRowCount(0);
        for (Probleme p : problemes) {
            modele.addRow(new Object[]{p.getTitre(), p.getPlateforme(),
                p.getDifficulteAffichee(), p.getTags().get(0), p.getLien()});
        }
    }

    private void ajouter() {
        int l = table.getSelectedRow();
        if (l < 0) {
            Style.erreur(this, "Sélectionnez d'abord un problème.");
            return;
        }
        try {
            new ListeDAO().ajouter(utilisateur().getId(), problemes.get(l), "");
            fenetre.ouvrir("Ma liste");
        } catch (SQLException e) {
            Style.erreur(this, Messages.sql(e,
                    "Ce problème est déjà dans votre liste."));
        }
    }

    private void importer() {
        Utilisateur u = utilisateur();
        new Tache<>(this, btnImporter, () -> new ProblemeDAO().importer(
                new CodeforcesService().problemes(
                        RecommandationService.min(u), RecommandationService.max(u))),
                nb -> {
                    rafraichir();
                    Style.info(this, nb + " nouveaux exercices enregistrés.");
                }).execute();
    }
}
