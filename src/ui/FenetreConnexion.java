package ui;

import dao.UtilisateurDAO;
import java.awt.*;
import java.awt.event.*;
import java.security.GeneralSecurityException;
import java.sql.SQLException;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import model.Utilisateur;
import service.CompteService;
import util.Messages;

public class FenetreConnexion extends JFrame implements ActionListener {

    private final JTextField txtNom = new JTextField();
    private final JPasswordField txtMotDePasse = new JPasswordField();
    private final JButton btnConnexion = Style.bouton("Se connecter", Style.BLEU);
    private final JButton btnInscription = Style.bouton("Créer un compte", Style.GRIS);
    private final UtilisateurDAO dao = new UtilisateurDAO();
    private final CompteService comptes = new CompteService();

    public FenetreConnexion() {
        super("CP Tracker : connexion");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JLabel titre = Style.texte("CP Tracker", 30, Font.BOLD, Color.WHITE);
        titre.setHorizontalAlignment(SwingConstants.CENTER);
        titre.setOpaque(true);
        titre.setBackground(Style.NUIT);
        titre.setBorder(new EmptyBorder(26, 0, 26, 0));
        add(titre, BorderLayout.NORTH);

        JPanel p = new JPanel(new GridLayout(6, 1, 0, 8));
        p.setBackground(Color.WHITE);
        p.setBorder(new EmptyBorder(20, 40, 28, 40));
        p.add(new JLabel("Nom d'utilisateur"));
        p.add(txtNom);
        p.add(new JLabel("Mot de passe"));
        p.add(txtMotDePasse);
        p.add(btnConnexion);
        p.add(btnInscription);
        add(p, BorderLayout.CENTER);

        btnConnexion.addActionListener(this);
        btnInscription.addActionListener(this);
        getRootPane().setDefaultButton(btnConnexion);   // touche Entrée
        setSize(400, 400);
        setLocationRelativeTo(null);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        try {
            if (e.getSource() == btnConnexion) connecter();
            else inscrire();
        } catch (SQLException ex) {
            Style.erreur(this, Messages.sql(ex));
        } catch (GeneralSecurityException ex) {
            Style.erreur(this, "Hachage impossible : " + ex.getMessage());
        }
    }

    private void connecter() throws SQLException, GeneralSecurityException {
        Utilisateur u = dao.connecter(txtNom.getText().trim(),
                new String(txtMotDePasse.getPassword()));
        if (u == null) {
            Style.erreur(this, "Nom d'utilisateur ou mot de passe incorrect.");
            return;
        }
        String premierHandle = u.aUnHandle() ? null : JOptionPane.showInputDialog(this,
                "Saisissez votre handle Codeforces pour le lier à votre compte.");
        if (!u.aUnHandle() && premierHandle == null) {
            ouvrir(u);
            return;
        }
        btnInscription.setEnabled(false);
        Tache<Utilisateur> synchro = new Tache<>(this, btnConnexion, () -> {
            comptes.synchroniser(u, premierHandle);
            return u;
        }, this::ouvrir) {
            @Override
            protected void done() {
                btnInscription.setEnabled(true);
                super.done();
            }

            @Override
            protected void echec(Throwable cause) {
                String message = cause instanceof SQLException sql
                        ? Messages.sql(sql, "Ce handle est déjà lié à un compte.")
                        : cause.getMessage();
                if (u.aUnHandle()) {
                    Style.info(FenetreConnexion.this, message
                            + "\nSynchronisation impossible. Affichage des données enregistrées.");
                    ouvrir(u);
                } else {
                    Style.erreur(FenetreConnexion.this, message);
                }
            }
        };
        btnConnexion.setText("Synchronisation Codeforces...");
        synchro.execute();
    }

    private void ouvrir(Utilisateur u) {
        new FenetrePrincipale(u).setVisible(true);
        dispose();
    }

    private void inscrire() {
        JTextField handle = new JTextField(16), email = new JTextField();
        handle.setText(txtNom.getText().trim());
        JPasswordField mdp = new JPasswordField(), mdp2 = new JPasswordField();
        if (!Style.formulaire(this, "Créer un compte",
                "Handle Codeforces", handle, "Email", email,
                "Mot de passe (8 caractères min.)", mdp, "Confirmer", mdp2)) {
            return;
        }
        String motDePasse = new String(mdp.getPassword());
        String pseudo = handle.getText().trim();
        if (pseudo.isEmpty()) {
            Style.erreur(this, "Saisissez votre handle Codeforces.");
        } else if (!email.getText().trim().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            Style.erreur(this, "L'email n'est pas valide.");
        } else if (motDePasse.length() < 8) {
            Style.erreur(this, "Le mot de passe est trop court.");
        } else if (!motDePasse.equals(new String(mdp2.getPassword()))) {
            Style.erreur(this, "Les deux mots de passe sont différents.");
        } else {
            String adresse = email.getText().trim();
            btnConnexion.setEnabled(false);
            Tache<String> inscription = new Tache<>(this, btnInscription,
                    () -> comptes.inscrire(pseudo, adresse, motDePasse), verifie -> {
                txtNom.setText(verifie);
                Style.info(this, "Compte créé avec succès. Vous pouvez vous connecter.");
            }) {
                @Override
                protected void echec(Throwable cause) {
                    if (cause instanceof SQLException sql) {
                        Style.erreur(FenetreConnexion.this, Messages.sql(sql,
                                "Ce handle ou cet email est déjà utilisé."));
                    } else {
                        super.echec(cause);
                    }
                }

                @Override
                protected void done() {
                    btnConnexion.setEnabled(true);
                    super.done();
                }
            };
            btnInscription.setText("Vérification du handle...");
            inscription.execute();
        }
    }
}
