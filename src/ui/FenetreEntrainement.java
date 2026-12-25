package ui;

import java.awt.*;
import java.net.URI;
import java.time.*;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import javax.swing.*;
import javax.swing.table.*;
import model.*;
import service.EntrainementService.Detail;

class FenetreEntrainement extends JDialog {
    private Detail detail;
    private final JLabel temps = Style.texte("", 32, Font.BOLD, Style.BLEU);
    private final JLabel etat = Style.texte("", 14, Font.BOLD, Style.NUIT);
    private final JLabel avis = Style.texte("", 13, Font.PLAIN, Style.GRIS);
    private final JProgressBar progression = new JProgressBar();
    private final JButton actualiser = Style.bouton("Actualiser les résultats", Style.BLEU);
    private final JButton terminer = Style.bouton("Terminer le contest", Style.ROUGE);
    private final Timer horloge = new Timer(500, e -> compter());
    private final JTextArea bilan = texte("");
    private final DefaultTableModel modele = new DefaultTableModel(
            new String[]{"Lettre", "Problème", "Difficulté", "Tags", "Statut", "Action"}, 0) {
        @Override public boolean isCellEditable(int ligne, int colonne) { return colonne == 5; }
    };
    private final JTable table = Style.tableau(modele);

    FenetreEntrainement(FenetrePrincipale parent, Detail initial,
            BiConsumer<ContestEntrainement, Boolean> synchroniser) {
        super(parent, "Contest d'entraînement", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        var c = initial.contest();
        var config = c.config();
        JPanel contenu = new JPanel(new BorderLayout(0, 10));
        contenu.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        contenu.setBackground(Style.FOND);
        JPanel haut = new JPanel(new BorderLayout(10, 6));
        haut.setOpaque(false);
        JTextArea nom = texte(config.nom());
        nom.setFont(temps.getFont().deriveFont(21f));
        haut.add(nom);
        haut.add(temps, BorderLayout.EAST);
        String creation = Style.DATE.format(Instant.ofEpochSecond(c.creation()).atZone(ZoneId.systemDefault()));
        String tags = config.tags().isEmpty() ? "Tous les tags" : String.join(", ", config.tags());
        JTextArea infos = texte("Difficulté  " + config.plage() + "      •      " + config.nombre()
                + " problème(s)      •      " + config.duree() + " min      •      Créé le " + creation
                + "\nTags  " + tags + "\nExclure les problèmes déjà résolus  " + (config.exclure() ? "Oui" : "Non"));
        JScrollPane cadre = new JScrollPane(infos);
        cadre.setPreferredSize(new Dimension(600, 76));
        cadre.setBorder(null);
        cadre.getViewport().setBackground(Style.FOND);
        haut.add(cadre, BorderLayout.SOUTH);
        contenu.add(haut, BorderLayout.NORTH);
        JPanel corps = new JPanel(new BorderLayout(0, 8));
        corps.setOpaque(false);
        progression.setStringPainted(true);
        progression.setForeground(Style.VERT);
        progression.setPreferredSize(new Dimension(300, 24));
        progression.setMaximum(config.nombre());
        progression.setVisible(!c.attente());
        corps.add(Style.barre(etat, progression), BorderLayout.NORTH);
        if (!c.attente()) {
            configurerTable();
            corps.add(Style.carte("Problèmes", Style.defiler(table)));
            bilan.setRows(5);
            bilan.setBackground(Color.WHITE);
            JScrollPane resultats = new JScrollPane(bilan);
            resultats.setBorder(BorderFactory.createLineBorder(Style.LIGNE));
            corps.add(resultats, BorderLayout.SOUTH);
        } else {
            corps.add(Style.texte("Les problèmes seront visibles au démarrage du contest.",
                    14, Font.PLAIN, Style.GRIS));
        }
        contenu.add(corps);
        JButton fermer = Style.bouton("Fermer", Style.GRIS);
        fermer.addActionListener(e -> dispose());
        actualiser.addActionListener(e -> synchroniser.accept(detail.contest(), false));
        terminer.addActionListener(e -> {
            if (Style.confirmer(this, "Voulez-vous terminer ce contest maintenant ?"))
                synchroniser.accept(detail.contest(), true);
        });
        JPanel bas = new JPanel(new BorderLayout(0, 6));
        bas.setOpaque(false);
        bas.add(avis, BorderLayout.NORTH);
        bas.add(Style.barre(actualiser, terminer, fermer));
        contenu.add(bas, BorderLayout.SOUTH);
        setContentPane(contenu);
        afficher(initial, false);
        setSize(c.attente() ? 790 : 950, c.attente() ? 340 : 640);
        setMinimumSize(new Dimension(750, c.attente() ? 320 : 540));
        setLocationRelativeTo(parent);
    }

    private static JTextArea texte(String valeur) {
        JTextArea t = new JTextArea(valeur);
        t.setEditable(false);
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        t.setBackground(Style.FOND);
        t.setForeground(Style.NUIT);
        t.setFont(new Font("SansSerif", Font.PLAIN, 13));
        return t;
    }

    private void configurerTable() {
        table.setRowHeight(38);
        int[] largeurs = {60, 260, 90, 240, 105, 95};
        for (int i = 0; i < largeurs.length; i++)
            table.getColumnModel().getColumn(i).setPreferredWidth(largeurs[i]);
        for (int i : new int[]{1, 3}) {
            table.getColumnModel().getColumn(i).setCellRenderer(new DefaultTableCellRenderer() {
                @Override protected void setValue(Object valeur) {
                    super.setValue(valeur);
                    setToolTipText(getText());
                }
            });
        }
        TableColumn action = table.getColumnModel().getColumn(5);
        JButton bouton = Style.bouton("Ouvrir", Style.BLEU);
        action.setCellRenderer((t, v, s, f, l, col) -> bouton);
        action.setCellEditor(new Ouvrir());
    }

    private class Ouvrir extends AbstractCellEditor implements TableCellEditor {
        private final JButton bouton = Style.bouton("Ouvrir", Style.BLEU);
        private String lien;

        Ouvrir() {
            bouton.addActionListener(e -> {
                fireEditingStopped();
                String url = lien;
                new Tache<Boolean>(FenetreEntrainement.this, bouton, () -> {
                    Desktop.getDesktop().browse(URI.create(url));
                    return true;
                }, ok -> {}) {
                    @Override protected void echec(Throwable cause) {
                        Style.erreur(FenetreEntrainement.this, "Impossible d'ouvrir le navigateur.");
                    }
                }.execute();
            });
        }
        @Override public Object getCellEditorValue() { return "Ouvrir"; }
        @Override public Component getTableCellEditorComponent(JTable t, Object v,
                boolean selection, int ligne, int colonne) {
            lien = detail.problemes().get(ligne).lien();
            return bouton;
        }
    }

    int id() { return detail.contest().id(); }
    void message(String texte) { avis.setText(texte); }
    void patience(boolean attente) {
        actualiser.setEnabled(!attente);
        if (attente) message("Synchronisation avec Codeforces…");
    }

    void afficher(Detail nouveau, boolean erreur) {
        var c = nouveau.contest();
        if (detail != null && c.revision() < detail.contest().revision()) return;
        detail = nouveau;
        etat.setText(c.statut().toString());
        progression.setValue(c.resolus());
        progression.setString(String.format("%d / %d résolus   •   %.1f %%", c.resolus(), c.config().nombre(), c.taux()));
        if (table.isEditing()) table.getCellEditor().cancelCellEditing();
        modele.setRowCount(0);
        for (var p : detail.problemes())
            modele.addRow(new Object[]{p.lettre(), p.titre(), p.difficulte(), p.tags(), p.statut(), "Ouvrir"});
        terminer.setVisible(c.actif());
        actualiser.setVisible(c.actif() || c.aSynchroniser());
        temps.setVisible(c.actif());
        if (c.actif()) {
            compter();
            horloge.start();
            bilan.setText("Nombre de tentatives  " + tentatives(nouveau));
        } else {
            horloge.stop();
            if (!c.attente()) bilan.setText(resume(nouveau));
        }
        message(erreur ? "Codeforces indisponible. Résultats conservés, nouvel essai automatique."
                : c.aSynchroniser() ? "Résultats provisoires. Vérification des dernières soumissions en cours." : " ");
        bilan.setCaretPosition(0);
        revalidate();
    }

    private void compter() {
        long restant = detail.contest().restant(Instant.now().getEpochSecond());
        temps.setText(duree(restant));
        temps.setForeground(restant <= 300 ? Style.ROUGE : Style.BLEU);
        terminer.setEnabled(restant > 0);
    }

    @Override public void dispose() {
        horloge.stop();
        super.dispose();
    }

    private static String duree(long secondes) {
        return String.format("%02d:%02d:%02d", secondes / 3600, secondes / 60 % 60, secondes % 60);
    }

    private static int tentatives(Detail d) {
        return d.problemes().stream().mapToInt(ProblemeEntrainement::tentatives).sum();
    }

    private static String lettres(List<ProblemeEntrainement> liste, boolean resolus) {
        String s = liste.stream().filter(p -> (p.resolution() > 0) == resolus)
                .map(ProblemeEntrainement::lettre).collect(Collectors.joining(", "));
        return s.isEmpty() ? "Aucun" : s;
    }

    static String resume(Detail d) {
        var c = d.contest();
        return String.format("Contest terminé !   %s%n%d problèmes résolus sur %d   •   Taux de réussite  %.1f %%"
                + "%nTemps utilisé  %s   •   Nombre de tentatives  %d%nRésolus  %s%nNon résolus  %s",
                c.config().nom(), c.resolus(), c.config().nombre(), c.taux(), duree(c.fin() - c.debut()),
                tentatives(d), lettres(d.problemes(), true), lettres(d.problemes(), false));
    }
}
