package ui;

import java.awt.*;
import java.sql.SQLException;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import model.Utilisateur;
import util.Messages;

// Classe mère des 5 écrans : même titre, mêmes marges, même chargement
public abstract class Ecran extends JPanel {

    protected final FenetrePrincipale fenetre;
    protected final JLabel titre;

    protected Ecran(FenetrePrincipale fenetre, String titre) {
        super(new BorderLayout(0, 14));
        this.fenetre = fenetre;
        this.titre = Style.texte(titre, 22, Font.BOLD, Style.NUIT);
        setBackground(Style.FOND);
        setBorder(new EmptyBorder(18, 20, 20, 20));
    }

    protected void composer(JComponent actions, JComponent haut,
            JComponent contenu) {
        JPanel entete = new JPanel(new BorderLayout(0, 12));
        entete.setOpaque(false);
        entete.add(titre, BorderLayout.CENTER);
        if (actions != null) entete.add(actions, BorderLayout.EAST);
        if (haut != null) entete.add(haut, BorderLayout.SOUTH);
        add(entete, BorderLayout.NORTH);
        add(contenu, BorderLayout.CENTER);
    }

    protected Utilisateur utilisateur() {
        return fenetre.getUtilisateur();
    }

    // Chaque écran lit ses propres données dans la base
    protected abstract void charger() throws SQLException;

    public void rafraichir() {
        try {
            charger();
        } catch (SQLException e) {
            Style.erreur(this, Messages.sql(e));
        }
    }
}
