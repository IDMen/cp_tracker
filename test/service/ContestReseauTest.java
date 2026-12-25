package service;

import java.time.LocalDateTime;
import java.util.HashSet;
import model.*;

public class ContestReseauTest {
    public static void main(String[] args) throws Exception {
        var service = new ContestService();
        var bilan = service.actualiser();
        System.out.println(bilan.message());
        var cles = new HashSet<String>();
        LocalDateTime precedent = LocalDateTime.now(Contest.TUNIS);
        for (ContestEnLigne c : bilan.contests()) {
            if (!cles.add(c.getPlateforme() + "/" + c.getIdExterne())
                    || c.getDebut().isBefore(precedent) || c.getDureeMin() <= 0
                    || !c.getLien().startsWith("https://")) throw new AssertionError(c.getNom());
            precedent = c.getDebut();
            System.out.println(c.getDebut() + " " + c.getDureeMin() + " " + c.getLien());
        }
        if (bilan.nombres().containsValue(null)) throw new AssertionError("Source indisponible");
    }
}
