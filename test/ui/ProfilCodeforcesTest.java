package ui;

import java.io.IOException;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import model.Utilisateur;
import service.CodeforcesService;

// Test autonome, sans MySQL ni accès réseau.
public class ProfilCodeforcesTest {
    private static class Api extends CodeforcesService {
        String reponse;
        int code = 200;

        @Override
        protected Reponse telecharger(String methode) throws IOException {
            if (!methode.equals("user.info?handles=Tourist")) {
                throw new AssertionError(methode);
            }
            if (reponse == null) throw new IOException("Hors ligne");
            return new Reponse(code, reponse);
        }
    }

    public static void main(String[] args) throws Exception {
        Api api = new Api();
        String valide = "{\"status\":\"OK\",\"result\":[{\"handle\":\"tourist\"}]}";
        String absent = "Ce handle Codeforces n'existe pas.";
        String erreur = "Impossible de vérifier le handle Codeforces. Veuillez réessayer.";
        refuser(api, 400, "{\"status\":\"FAILED\",\"comment\":\"User with handle Tourist not found\"}", absent);
        refuser(api, 200, "{\"status\":\"OK\",\"result\":[]}", absent);
        refuser(api, 503, valide, erreur);
        refuser(api, 400, valide, erreur);
        for (String contenu : new String[]{null, "", "null", "[]", "<html>Erreur</html>",
                "{status:OK,result:[{handle:tourist}]}", valide + " erreur",
                valide.replace("\"OK\"", "[\"OK\"]"), valide.replace("OK", "FAILED"),
                valide.replace("tourist", "other"), valide.replace("\"tourist\"", "null"),
                valide.replace("\"tourist\"", "123"), valide.replace("}]","},{}]"),
                "{\"status\":\"OK\",\"result\":[{}]}", "{\"status\":\"OK\"}"}) {
            refuser(api, 200, contenu, erreur);
        }
        api.reponse = valide;
        if (!"tourist".equals(api.verifierHandle("Tourist").valeur())) throw new AssertionError();
        SwingUtilities.invokeAndWait(() -> {
            JLabel label = new JLabel();
            Integer[] ratings = {null, 1199, 1200, 1400, 1600, 1900, 2100, 2300, 2400, 2600, 3000};
            int[] couleurs = {0, 0x808080, 0x008000, 0x03A89E, 0x0000FF, 0xAA00AA,
                    0xFF8C00, 0xFF8C00, 0xFF0000, 0xFF0000, 0xFF0000};
            for (int i = 0; i < ratings.length; i++) {
                ProfilPanel.afficherHandle(label,
                        new Utilisateur(1, "demo", "", "tourist", ratings[i], null, null));
                if ((label.getForeground().getRGB() & 0xFFFFFF) != couleurs[i]) {
                    throw new AssertionError("Couleur : " + ratings[i]);
                }
                if (i == ratings.length - 1 ? !label.getText().contains("#000000'>t</font>ourist")
                        : !"tourist".equals(label.getText())) throw new AssertionError(label.getText());
            }
        });
        System.out.println("OK - vérification du handle et couleurs du profil");
    }

    private static void refuser(Api api, int code, String contenu, String message)
            throws InterruptedException {
        api.code = code;
        api.reponse = contenu;
        try {
            api.verifierHandle("Tourist");
            throw new AssertionError("Réponse acceptée : " + contenu);
        } catch (IOException e) {
            if (!message.equals(e.getMessage())) throw new AssertionError(e);
        }
    }
}