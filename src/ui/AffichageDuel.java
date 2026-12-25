package ui;

import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.net.URI;
import java.time.*;
import java.time.format.DateTimeFormatter;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.table.*;
import model.Duel;
import model.Duel.Profil;

final class AffichageDuel {
    static final Color ORANGE = new Color(0xBC5600);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")
            .withZone(ZoneId.of("Africa/Tunis"));

    static JButton bouton(String nom, Color couleur) {
        JButton bouton = Style.bouton(nom, couleur);
        bouton.addPropertyChangeListener("enabled", e ->
                bouton.setBackground(bouton.isEnabled() ? couleur : Style.LIGNE));
        return bouton;
    }

    static String date(long secondes) { return DATE.format(Instant.ofEpochSecond(secondes)); }

    static String chrono(long s) {
        return "%02d:%02d:%02d".formatted(s / 3600, s / 60 % 60, s % 60);
    }

    static Color couleur(Object valeur) {
        if (String.valueOf(valeur).startsWith("Résolu ")) return Style.VERT;
        return switch (String.valueOf(valeur)) {
            case "En attente", "Tenté", "Vérification" -> ORANGE;
            case "En cours" -> Style.BLEU;
            case "Victoire", "Résolu" -> Style.VERT;
            case "Défaite" -> Style.ROUGE;
            default -> Style.GRIS;
        };
    }

    static JTable tableau(DefaultTableModel modele, int... largeurs) {
        JTable table = Style.tableau(modele);
        table.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 12));
        table.setSelectionBackground(new Color(0xE4EFFF));
        table.setSelectionForeground(Style.NUIT);
        for (int i = 0; i < largeurs.length; i++)
            table.getColumnModel().getColumn(i).setPreferredWidth(largeurs[i]);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean choisi, boolean focus, int l, int c) {
                super.getTableCellRendererComponent(t, v, choisi, false, l, c);
                setToolTipText(null);
                setForeground(Style.NUIT);
                setHorizontalAlignment(CENTER);
                if (v instanceof Profil p) {
                    ProfilPanel.afficherHandle(this, p.handle(), p.rating());
                    setToolTipText(p.handle());
                } else if (v instanceof Duel.Statut || v instanceof Duel.Resultat
                        || t.getColumnName(c).toLowerCase().contains("statut")) {
                    setForeground(couleur(v));
                    setFont(t.getFont().deriveFont(Font.BOLD));
                } else if (t.getColumnName(c).equals("Problème")) {
                    setHorizontalAlignment(LEFT);
                    setToolTipText(getText());
                }
                return this;
            }
        });
        return table;
    }

    static JPanel profil(Profil p) {
        JPanel carte = new JPanel(new BorderLayout(10, 0));
        carte.setBackground(Color.WHITE);
        carte.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        JLabel nom = Style.texte("", 18, Font.BOLD, Style.NUIT);
        ProfilPanel.afficherHandle(nom, p.handle(), p.rating());
        nom.setToolTipText(p.handle());
        JPanel texte = new JPanel(new GridLayout(3, 1));
        texte.setOpaque(false);
        texte.add(nom);
        texte.add(Style.texte("Rating " + (p.rating() == null ? "—" : p.rating())
                + "   ·   Max " + (p.maximum() == null ? "—" : p.maximum()), 13, Font.BOLD, Style.NUIT));
        texte.add(Style.texte(p.rang() == null ? "Non classé" : p.rang(), 13, Font.PLAIN, Style.GRIS));
        carte.add(texte);
        if (p.photo() != null) {
            JLabel photo = new JLabel();
            carte.add(photo, BorderLayout.WEST);
            new SwingWorker<ImageIcon, Void>() {
                protected ImageIcon doInBackground() throws Exception {
                    URI uri = URI.create(p.photo().startsWith("//") ? "https:" + p.photo() : p.photo());
                    if (!"https".equals(uri.getScheme()) || !uri.getHost().endsWith(".codeforces.com")) return null;
                    var connexion = uri.toURL().openConnection();
                    connexion.setConnectTimeout(4000);
                    connexion.setReadTimeout(4000);
                    try (var flux = connexion.getInputStream()) {
                        var image = ImageIO.read(flux);
                        return image == null ? null : new ImageIcon(image.getScaledInstance(54, 54, Image.SCALE_SMOOTH));
                    }
                }
                protected void done() {
                    try { photo.setIcon(get()); }
                    catch (Exception ignore) { photo.setVisible(false); }
                }
            }.execute();
        }
        return carte;
    }

    static JPanel faceAFace(Profil a, Profil b) {
        JPanel panneau = new JPanel(new GridBagLayout());
        panneau.setOpaque(false);
        var c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weightx = 1;
        panneau.add(profil(a), c);
        c.weightx = 0;
        panneau.add(Style.texte("  VS  ", 24, Font.BOLD, Style.BLEU), c);
        c.weightx = 1;
        panneau.add(profil(b), c);
        return panneau;
    }

    static String invitation(Duel d) {
        var c = d.config();
        return "Duel Codeforces : " + d.joueur().handle() + " VS " + d.adversaire().handle()
                + "\nDifficulté " + c.plage() + " · " + c.nombre() + " problème(s) · " + c.duree() + " min"
                + "\nDépart à convenir ensemble. Soumissions individuelles uniquement."
                + "\n1 point par problème résolu. À égalité, la plus faible pénalité gagne :"
                + "\nminutes écoulées jusqu’au premier OK + 20 min par erreur antérieure"
                + " (hors compilation et jugements en cours), uniquement sur les problèmes résolus."
                + "\nMême score et même pénalité : égalité.";
    }

    static String liens(Duel d) {
        if (d.attente()) throw new IllegalStateException("Duel en attente.");
        StringBuilder texte = new StringBuilder("Duel Codeforces • Fin le " + date(d.finPrevue()) + " (Tunis)");
        for (var p : d.problemes()) texte.append("\n").append(p.lettre()).append(" — ").append(p.lien());
        return texte.toString();
    }

    static void copier(Component parent, String texte) {
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(texte), null);
            Style.info(parent, "Texte copié dans le presse-papiers.");
        } catch (IllegalStateException e) {
            Style.erreur(parent, "Presse-papiers indisponible.");
        }
    }
}
