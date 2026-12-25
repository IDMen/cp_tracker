package ui;

import dao.UtilisateurDAO;
import java.awt.*;
import java.awt.event.*;
import java.sql.SQLException;
import java.util.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import model.Utilisateur;
import util.Messages;

// Menu à gauche, écrans au centre dans un CardLayout
public class FenetrePrincipale extends JFrame implements ActionListener {

    private Utilisateur utilisateur;
    private final CardLayout cartes = new CardLayout();
    private final JPanel centre = new JPanel(cartes);
    private final JPanel liens = new JPanel(new GridLayout(0, 1, 0, 6));
    private final JLabel lblCompte = Style.texte("", 13, Font.PLAIN,
            new Color(0xB9C4DC));
    private final Map<String, Ecran> ecrans = new LinkedHashMap<>();
    private final Map<String, JButton> boutons = new HashMap<>();

    public FenetrePrincipale(Utilisateur utilisateur) {
        super("CP Tracker");
        this.utilisateur = utilisateur;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        add(menuGauche(), BorderLayout.WEST);
        add(centre, BorderLayout.CENTER);
        ajouter("Tableau de bord", new TableauPanel(this));
        ajouter("Profil Codeforces", new ProfilPanel(this));
        ajouter("Recommandations", new RecommandationPanel(this));
        ajouter("Ma liste", new ListePanel(this));
        ajouter("Contests", new ContestPanel(this));
        ajouter("Défis 1v1", new ArenaPanel(this));
        setSize(1120, 700);
        setMinimumSize(new Dimension(1000, 620));
        setLocationRelativeTo(null);
        rechargerUtilisateur();
        ouvrir("Tableau de bord");
    }

    private void ajouter(String nom, Ecran ecran) {
        ecrans.put(nom, ecran);
        centre.add(ecran, nom);
        JButton b = Style.bouton(nom, Style.NUIT);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.addActionListener(this);
        boutons.put(nom, b);
        liens.add(b);
    }

    private JPanel menuGauche() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Style.NUIT);
        p.setPreferredSize(new Dimension(200, 0));
        p.setBorder(new EmptyBorder(20, 12, 16, 12));
        JLabel titre = Style.texte("CP Tracker", 22, Font.BOLD, Color.WHITE);
        titre.setBorder(new EmptyBorder(0, 10, 22, 0));
        p.add(titre, BorderLayout.NORTH);

        liens.setOpaque(false);
        JPanel haut = new JPanel(new BorderLayout());
        haut.setOpaque(false);
        haut.add(liens, BorderLayout.NORTH);
        p.add(haut, BorderLayout.CENTER);

        JButton quitter = Style.bouton("Se déconnecter", Style.GRIS);
        quitter.addActionListener(e -> {
            new FenetreConnexion().setVisible(true);
            dispose();
        });
        JPanel bas = new JPanel(new GridLayout(2, 1, 0, 8));
        bas.setOpaque(false);
        lblCompte.setBorder(new EmptyBorder(0, 10, 0, 0));
        bas.add(lblCompte);
        bas.add(quitter);
        p.add(bas, BorderLayout.SOUTH);
        return p;
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        ouvrir(e.getActionCommand());
    }

    public void ouvrir(String nom) {
        boutons.forEach((n, b) ->
                b.setBackground(n.equals(nom) ? Style.BLEU : Style.NUIT));
        cartes.show(centre, nom);
        ecrans.get(nom).rafraichir();     // polymorphisme
    }

    public Utilisateur getUtilisateur() {
        return utilisateur;
    }

    // À appeler après une synchronisation : le rating a pu changer
    public void rechargerUtilisateur() {
        try {
            utilisateur = new UtilisateurDAO().trouverParId(utilisateur.getId());
        } catch (SQLException e) {
            Style.erreur(this, Messages.sql(e));
        }
        lblCompte.setText(utilisateur.getNomUtilisateur());
    }
}
