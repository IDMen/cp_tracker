package ui;

import java.awt.*;
import java.time.format.DateTimeFormatter;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.table.*;

// Tout le style de l'application est ici : une seule classe à modifier
public class Style {

    public static final Color NUIT = new Color(0x15203B),
            BLEU = new Color(0x1F6FEB), FOND = new Color(0xF3F5F9),
            GRIS = new Color(0x5B6475), ROUGE = new Color(0xD1343B),
            VERT = new Color(0x1E8E4E), JAUNE = new Color(0xE0A100),
            LIGNE = new Color(0xDDE2EB);
    public static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private Style() { }

    public static JLabel texte(String s, int taille, int style, Color c) {
        JLabel l = new JLabel(s);
        l.setFont(new Font("SansSerif", style, taille));
        l.setForeground(c);
        return l;
    }

    public static JButton bouton(String s, Color fond) {
        JButton b = new JButton(s);
        b.setUI(new BasicButtonUI());
        b.setFont(new Font("SansSerif", Font.BOLD, 13));
        b.setForeground(Color.WHITE);
        b.setBackground(fond);
        b.setBorder(new EmptyBorder(9, 12, 9, 12));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    // Une carte blanche avec un titre
    public static JPanel carte(String titre, JComponent c) {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBackground(Color.WHITE);
        p.setBorder(new EmptyBorder(10, 14, 10, 14));
        p.add(texte(titre, 14, Font.BOLD, NUIT), BorderLayout.NORTH);
        p.add(c, BorderLayout.CENTER);
        return p;
    }

    // Une rangée de composants, alignés à gauche
    public static JPanel barre(JComponent... composants) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        p.setOpaque(false);
        for (JComponent c : composants) p.add(c);
        return p;
    }

    public static DefaultTableModel modele(String... colonnes) {
        return new DefaultTableModel(colonnes, 0) {
            @Override
            public boolean isCellEditable(int ligne, int colonne) {
                return false;
            }
        };
    }

    public static JTable tableau(DefaultTableModel modele) {
        JTable t = new JTable(modele);
        t.setRowHeight(30);
        t.setFont(new Font("SansSerif", Font.PLAIN, 13));
        t.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 13));
        t.getTableHeader().setReorderingAllowed(false);
        t.setGridColor(LIGNE);
        t.setShowVerticalLines(false);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tb, Object v,
                    boolean choisi, boolean focus, int l, int c) {
                super.getTableCellRendererComponent(tb, v, choisi, false, l, c);
                if (!choisi) setForeground(couleur(String.valueOf(getText())));
                return this;
            }
        });
        return t;
    }

    private static Color couleur(String s) {
        switch (s) {
            case "Accepted": case "Résolu": return VERT;
            case "Wrong Answer": return ROUGE;
            case "En cours": case "Time Limit": return new Color(0x9A6B00);
            default: return NUIT;
        }
    }

    public static JScrollPane defiler(JTable t) {
        JScrollPane sp = new JScrollPane(t);
        sp.setBorder(BorderFactory.createLineBorder(LIGNE));
        sp.getViewport().setBackground(Color.WHITE);
        return sp;
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "CP Tracker",
                JOptionPane.INFORMATION_MESSAGE);
    }

    public static void erreur(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Attention",
                JOptionPane.WARNING_MESSAGE);
    }

    public static boolean confirmer(Component parent, String question) {
        return JOptionPane.showConfirmDialog(parent, question, "Confirmation",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    // Formulaire : une étiquette et un champ par ligne, puis OK / Annuler
    public static boolean formulaire(Component parent, String titre,
            Object... etiquettesEtChamps) {
        JPanel p = new JPanel(new GridLayout(0, 2, 10, 10));
        for (int i = 0; i < etiquettesEtChamps.length; i += 2) {
            p.add(new JLabel(etiquettesEtChamps[i] + " :"));
            p.add((Component) etiquettesEtChamps[i + 1]);
        }
        return JOptionPane.showConfirmDialog(parent, p, titre,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE)
                == JOptionPane.OK_OPTION;
    }
}
