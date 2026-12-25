package service;

import java.sql.Statement;
import java.util.Set;
import model.ContestEntrainement.Configuration;
import static service.DuelTest.*;

public class DuelReseauTest {
    public static void main(String[] args) throws Exception {
        if (args.length == 0) isoler(DuelReseauTest::tester);
        isoler(DuelReseauTest::rejouer);
    }

    private static void rejouer(String base, Statement s) throws Exception {
        var api = new CodeforcesService();
        var dao = new dao.DuelDAO();
        var service = new DuelService(api);
        var profils = service.verifier(joueur, "Petr");
        var catalogue = api.problemes(800,3500);
        long hier = java.time.Instant.now().getEpochSecond() - 86400;
        var essais = api.envois("tourist", 0, true);
        for (var ok : essais) {
            if (!"OK".equals(ok.verdict()) || ok.date() > hier) continue;
            var pb = catalogue.stream().filter(p -> p.getCode().equals(ok.concours() + ok.indice())).findFirst();
            if (pb.isEmpty()) continue;
            var c = new Configuration("Duel",800,3500,1,15,Set.of(),false);
            int id = dao.enregistrer(1,null,profils.joueur(),profils.adversaire(),c,java.util.List.of(pb.get()));
            service.demarrer(1,service.consulter(1,id));
            // Rejouer uniquement dans le schéma temporaire, à partir d'un envoi public réel.
            s.execute("UPDATE duels SET date_debut=" + ok.date() + ",date_fin_prevue="
                    + (ok.date()+900) + " WHERE id=" + id);
            var fin = service.synchroniser(1,id,false);
            verifier(fin.termine() && fin.moi().points() == 1
                    && fin.problemes().getFirst().moi().resolution() == ok.date());
            System.out.println("OK duel expire, verdict et horodatage Codeforces reels");
            return;
        }
        throw new AssertionError("Aucun envoi admissible");
    }

    private static void tester(String base, Statement s) throws Exception {
        var service = new DuelService();
        var profils = service.verifier(joueur, "Petr");
        verifier(profils.joueur().handle().equalsIgnoreCase("tourist")
                && profils.adversaire().handle().equalsIgnoreCase("Petr"));
        try {
            service.verifier(joueur, "qa_missing_ab973850");
            throw new AssertionError();
        } catch (java.io.IOException e) {
            verifier(e.getMessage().contains("n'existe pas"));
        }
        System.out.println("OK profils et handle inexistant");
        int id = service.enregistrer(joueur, null, "Petr",
                new Configuration("Duel", 1000, 2000, 3, 15, Set.of("math"), true));
        var attente = service.consulter(1,id);
        verifier(attente.problemes().isEmpty());
        var d = service.demarrer(1,attente);
        verifier(d.problemes().size() == 3);
        System.out.println("OK generation avec historiques reels des deux joueurs");
        ui.DuelSwingTest.verifier(joueur, attente, d);
        verifier(service.synchroniser(1,id,true).abandon());
        new CompteService().synchroniser(autre, "");
        verifier(compter(s, "soumissions") > 0);
        System.out.println("OK synchronisation Codeforces existante et enregistrement MySQL");
    }
}
