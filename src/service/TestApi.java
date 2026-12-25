package service;

import model.DonneesCodeforces;

public class TestApi {

    public static void main(String[] args) throws Exception {
        System.out.println("Java " + System.getProperty("java.version"));
        DonneesCodeforces d = new CodeforcesService().charger("tourist");
        System.out.println("Handle : " + d.getHandle());
        System.out.println("Rating : " + d.getRating());
        System.out.println("Contests : " + d.getHistorique().size());
        System.out.println("Soumissions : " + d.getSoumissions().size());
    }
}