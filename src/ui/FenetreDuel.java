package ui;

import java.awt.*;
import java.time.Instant;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.table.*;
import model.Duel;
import model.DuelProbleme;
import static ui.AffichageDuel.*;

class FenetreDuel extends JDialog {
    private Duel duel;
    private final JLabel temps = Style.texte("", 31, Font.BOLD, Style.NUIT);
    private final JLabel message = Style.texte("", 13, Font.BOLD, ORANGE);
    private final JLabel gauche = Style.texte("", 17, Font.BOLD, Style.NUIT);
    private final JLabel droite = Style.texte("", 17, Font.BOLD, Style.NUIT);
    private final JProgressBar moi = new JProgressBar(0, 1000), autre = new JProgressBar(0, 1000);
    private final JButton actualiser = bouton("Actualiser les scores", Style.BLEU);
    private final JButton abandon = bouton("Abandonner", Style.ROUGE);
    private final Timer animation = new Timer(25, e -> avancer());
    private final DefaultTableModel modele = new DefaultTableModel(
            new String[]{"Lettre", "Problème", "Difficulté", "Mon statut", "Statut adverse", "Action"}, 0) {
        public boolean isCellEditable(int l, int c) { return c == 5; }
    };
    private final JTable table = tableau(modele, 60, 260, 80, 128, 128, 90);

    FenetreDuel(FenetrePrincipale parent, Duel d, Consumer<Boolean> synchroniser) {
        super(parent, "Défis 1v1 • Duel Codeforces", false);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel fond = new JPanel(new BorderLayout(0, 12));
        fond.setBackground(Style.FOND);
        fond.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        setContentPane(fond);
        JPanel haut = new JPanel(new BorderLayout(10, 6));
        haut.setOpaque(false);
        haut.add(faceAFace(d.joueur(), d.adversaire()), BorderLayout.NORTH);
        temps.setHorizontalAlignment(SwingConstants.CENTER);
        haut.add(temps);
        JPanel scores = new JPanel(new GridLayout(1, 2, 24, 0));
        scores.setOpaque(false);
        scores.add(score(gauche, moi, Style.BLEU));
        scores.add(score(droite, autre, Style.VERT));
        haut.add(scores, BorderLayout.SOUTH);
        fond.add(haut, BorderLayout.NORTH);
        JButton ouvrir = Style.bouton("Ouvrir", Style.BLEU);
        var action = table.getColumnModel().getColumn(5);
        action.setCellRenderer((t, v, s, f, l, c) -> ouvrir);
        action.setCellEditor(new Editeur());
        table.setRowHeight(33);
        fond.add(Style.carte("Problèmes   •   " + d.config().plage() + "   •   "
                + d.config().duree() + " min   •   Heure de Tunis", Style.defiler(table)));
        JPanel bas = new JPanel(new BorderLayout(0, 8));
        bas.setOpaque(false);
        JButton copier = Style.bouton("Copier les problèmes", Style.GRIS);
        copier.addActionListener(e -> copier(this, liens(duel)));
        actualiser.addActionListener(e -> synchroniser.accept(false));
        abandon.addActionListener(e -> {
            if (Style.confirmer(this, "Êtes-vous sûr de vouloir abandonner ?\nCe duel sera enregistré comme une défaite."))
                synchroniser.accept(true);
        });
        bas.add(message, BorderLayout.NORTH);
        bas.add(Style.barre(actualiser, copier, abandon));
        fond.add(bas, BorderLayout.SOUTH);
        afficher(d);
        setMinimumSize(new Dimension(820, 530));
        setSize(960, 665);
        setLocationRelativeTo(parent);
    }

    private JPanel score(JLabel texte, JProgressBar barre, Color couleur) {
        JPanel bloc = new JPanel(new BorderLayout(0, 5));
        bloc.setOpaque(false);
        barre.setForeground(couleur);
        barre.setBackground(Style.LIGNE);
        barre.setBorderPainted(false);
        bloc.add(texte, BorderLayout.NORTH);
        bloc.add(barre);
        return bloc;
    }

    private int cible(Duel.Score s) { return 1000 * s.points() / duel.config().nombre(); }

    private void avancer() {
        moi.setValue(moi.getValue() + Math.clamp(cible(duel.moi()) - moi.getValue(), -50, 50));
        autre.setValue(autre.getValue() + Math.clamp(cible(duel.autre()) - autre.getValue(), -50, 50));
        if (moi.getValue() == cible(duel.moi()) && autre.getValue() == cible(duel.autre())) animation.stop();
    }

    private String bilan(Duel.Score s, boolean joueur) {
        int essais = duel.problemes().stream().mapToInt(p -> (joueur ? p.moi() : p.autre()).tentatives()).sum();
        return s.points() + " / " + duel.config().nombre() + "   ·   " + s.penalite()
                + " min de pénalité   ·   " + essais + (essais == 1 ? " essai" : " essais");
    }

    private String statut(DuelProbleme.Suivi suivi) {
        if (duel.termine() && suivi.resolution() > 0) return "Résolu " + date(suivi.resolution()).substring(11);
        return suivi.statut();
    }

    void afficher(Duel d) {
        duel = d;
        gauche.setText(bilan(d.moi(), true));
        droite.setText(bilan(d.autre(), false));
        animation.start();
        if (table.isEditing()) table.getCellEditor().cancelCellEditing();
        modele.setRowCount(0);
        for (var p : d.problemes())
            modele.addRow(new Object[]{p.lettre(), p.titre(), p.difficulte(), statut(p.moi()), statut(p.autre()), "Ouvrir"});
        actualiser.setVisible(!d.termine());
        abandon.setVisible(d.actif());
        if (d.termine()) {
            setTitle("Défis 1v1 • Résultats du duel");
            temps.setText(d.resultat() + (d.abandon() ? " par abandon" : "") + "   ·   " + chrono(d.fin() - d.debut()));
            temps.setForeground(couleur(d.resultat()));
        }
        etat(false, "");
        seconde();
    }

    void seconde() {
        if (duel.termine()) return;
        long reste = duel.restant(Instant.now().getEpochSecond());
        temps.setText(chrono(reste));
        temps.setForeground(reste <= 300 ? Style.ROUGE : Style.NUIT);
        if (reste == 0) abandon.setEnabled(false);
    }

    void etat(boolean charge, String alerte) {
        actualiser.setEnabled(!charge);
        abandon.setEnabled(!charge && duel.restant(Instant.now().getEpochSecond()) > 0);
        String texte = duel.termine() ? "Début le " + date(duel.debut()) + "   •   Fin le " + date(duel.fin())
                : duel.actif() ? "Fin prévue le " + date(duel.finPrevue())
                : "Résultat en attente de vérification";
        message.setForeground(alerte.isEmpty() ? Style.GRIS : ORANGE);
        message.setText(!alerte.isEmpty() ? alerte : charge ? "Synchronisation en cours…" : texte);
    }

    int identifiant() { return duel.id(); }

    @Override public void dispose() {
        animation.stop();
        super.dispose();
    }

    private class Editeur extends AbstractCellEditor implements TableCellEditor {
        private final JButton bouton = Style.bouton("Ouvrir", Style.BLEU);
        private int ligne;

        Editeur() {
            bouton.addActionListener(e -> {
                String lien = duel.problemes().get(ligne).lien();
                fireEditingStopped();
                new Tache<>(FenetreDuel.this, bouton, () -> {
                    try { Desktop.getDesktop().browse(java.net.URI.create(lien)); }
                    catch (Exception erreur) { throw new IllegalStateException("Impossible d’ouvrir " + lien); }
                    return true;
                }, ok -> {}).execute();
            });
        }
        public Object getCellEditorValue() { return "Ouvrir"; }
        public Component getTableCellEditorComponent(JTable t, Object v, boolean s, int l, int c) {
            ligne = l;
            return bouton;
        }
    }
}
