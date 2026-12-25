package util;

import java.security.*;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

// Hachage des mots de passe : on ne stocke jamais le mot de passe en clair
public class MotDePasse {

    private MotDePasse() { }

    // Sel aléatoire, différent pour chaque utilisateur
    public static String genererSel() {
        byte[] sel = new byte[16];
        new SecureRandom().nextBytes(sel);
        return Base64.getEncoder().encodeToString(sel);
    }

    public static String hacher(String motDePasse, String sel)
            throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(motDePasse.toCharArray(),
                Base64.getDecoder().decode(sel), 600000, 256);
        byte[] h = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).getEncoded();
        return Base64.getEncoder().encodeToString(h);
    }

    public static boolean verifier(String saisi, String sel, String hash)
            throws GeneralSecurityException {
        return MessageDigest.isEqual(
                hacher(saisi, sel).getBytes(), hash.getBytes());
    }
}
