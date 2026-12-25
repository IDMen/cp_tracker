package service;

import com.google.gson.*;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import model.Probleme;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

public class ImportProblemeService {
    static final String INVALIDE = "Veuillez saisir un lien de problème valide.";
    static final String NON_SUPPORTE = "Cette plateforme n'est pas prise en charge.";
    static final String ABSENT = "Ce problème n'existe pas sur cette plateforme.";
    static final String RESEAU = "Impossible de récupérer les informations. Vérifiez votre connexion Internet.";
    static final String INDISPONIBLE = "Les informations de ce problème sont momentanément indisponibles.";
    private static final String ATCODER = "https://kenkoooo.com/atcoder/resources/";
    private static final String ARCHIVE = "https://raw.githubusercontent.com/termicoder/codechef-archive/"
            + "49cb8e52db81d30aa8187cc04b0bd32dd919f928/extract/";

    private final Catalogues sources;
    private final CodeforcesService codeforces;

    public ImportProblemeService() {
        this(new Catalogues(), new CodeforcesService());
    }

    ImportProblemeService(Catalogues sources, CodeforcesService codeforces) {
        this.sources = sources;
        this.codeforces = codeforces;
    }

    record Lien(String plateforme, String concours, String code, String url) {}

    static Lien analyser(String saisie) throws IOException {
        URI uri;
        try {
            uri = new URI(saisie == null ? "" : saisie.trim());
        } catch (URISyntaxException e) {
            throw new IOException(INVALIDE);
        }
        if (uri.getHost() == null || uri.getRawUserInfo() != null || uri.getPort() != -1
                || !uri.getRawAuthority().equalsIgnoreCase(uri.getHost())
                || !("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))) {
            throw new IOException(INVALIDE);
        }
        String chemin = uri.getRawPath().replaceFirst("/$", "");
        Matcher m;
        switch (uri.getHost().toLowerCase(Locale.ROOT)) {
            case "codeforces.com", "www.codeforces.com":
                m = Pattern.compile("/(contest|gym)/([1-9][0-9]{0,8})/problem/([A-Za-z][A-Za-z0-9]{0,9})").matcher(chemin);
                if (!m.matches()) {
                    m = Pattern.compile("/(problemset/problem)/([1-9][0-9]{0,8})/([A-Za-z][A-Za-z0-9]{0,9})").matcher(chemin);
                    if (!m.matches()) break;
                }
                String id = m.group(2), index = m.group(3).toUpperCase(Locale.ROOT);
                boolean gym = m.group(1).equals("gym");
                return new Lien("Codeforces", id, index, "https://codeforces.com/"
                        + (gym ? "gym/" + id + "/problem/" : "problemset/problem/" + id + "/") + index);
            case "www.codechef.com", "codechef.com":
                m = Pattern.compile("(?:/([A-Za-z0-9_]{1,40}))?/problems/([A-Za-z0-9_]{1,80})").matcher(chemin);
                if (!m.matches()) break;
                String concours = m.group(1) == null ? "PRACTICE" : m.group(1).toUpperCase(Locale.ROOT);
                String code = m.group(2).toUpperCase(Locale.ROOT);
                return new Lien("CodeChef", concours, code, "https://www.codechef.com/problems/" + code);
            case "leetcode.com", "www.leetcode.com":
                m = Pattern.compile("/problems/([a-z0-9]+(?:-[a-z0-9]+)*)(?:/description)?").matcher(chemin);
                if (!m.matches() || m.group(1).length() > 160) break;
                return new Lien("LeetCode", null, m.group(1), "https://leetcode.com/problems/" + m.group(1) + "/");
            case "atcoder.jp":
                m = Pattern.compile("/contests/([a-zA-Z0-9_-]{1,64})/tasks/([a-zA-Z0-9_-]{1,100})").matcher(chemin);
                if (!m.matches()) break;
                return new Lien("AtCoder", m.group(1), m.group(2), "https://atcoder.jp" + chemin);
            case "cses.fi":
                m = Pattern.compile("/problemset/task/([1-9][0-9]{0,9})").matcher(chemin);
                if (!m.matches()) break;
                return new Lien("CSES", null, m.group(1), "https://cses.fi" + chemin + "/");
            default:
                throw new IOException(NON_SUPPORTE);
        }
        throw new IOException(INVALIDE);
    }

    public Probleme importer(String saisie) throws IOException, InterruptedException {
        Lien lien = analyser(saisie);
        try {
            Probleme p = switch (lien.plateforme()) {
                case "Codeforces" -> codeforces.probleme(Integer.parseInt(lien.concours()),
                        lien.code(), lien.url().contains("/gym/"));
                case "CodeChef" -> codechef(lien);
                case "LeetCode" -> leetcode(lien);
                case "AtCoder" -> atcoder(lien);
                case "CSES" -> cses(lien);
                default -> throw new IOException(NON_SUPPORTE);
            };
            if (p == null || p.getTitre() == null || p.getTitre().isBlank()) throw new IOException(INDISPONIBLE);
            return p;
        } catch (JsonParseException | IllegalStateException | ClassCastException
                | NumberFormatException | NullPointerException | UnsupportedOperationException e) {
            throw new IOException(INDISPONIBLE, e);
        }
    }

    private Probleme creer(Lien lien, String titre, Integer difficulte) {
        return new Probleme(0, lien.plateforme(), lien.code(), titre, lien.url(), difficulte);
    }

    private Probleme leetcode(Lien lien) throws IOException {
        JsonObject fiche = sources.index("leetcode").getAsJsonObject(lien.code());
        if (fiche == null) throw new IOException(ABSENT);
        Probleme p = creer(lien, texte(fiche, "titre"), null);
        p.setDifficulteTexte(texte(fiche, "niveau"));
        tags(p, fiche.get("tags"));
        return p;
    }

    private Probleme codechef(Lien lien) throws IOException, InterruptedException {
        JsonObject fiche = sources.index("codechef").getAsJsonObject(lien.code());
        if (fiche == null) throw new IOException(INDISPONIBLE);
        String concours = lien.concours();
        JsonArray liste = fiche.getAsJsonArray("concours");
        if (concours.equals("PRACTICE")) {
            if (fiche.has("titre")) return creer(lien, texte(fiche, "titre"), null);
            if (liste == null || liste.isEmpty()) throw new IOException(INDISPONIBLE);
            concours = liste.get(0).getAsString();
        }
        if (liste == null || !liste.contains(new JsonPrimitive(concours))) throw new IOException(INDISPONIBLE);
        String url = ARCHIVE + concours + "/" + lien.code() + "/.problem";
        JsonObject donnees = JsonParser.parseString(sources.lire("chef-" + concours + "-"
                + lien.code() + ".json", url)).getAsJsonObject();
        if (!lien.code().equals(texte(donnees, "problem_code"))
                || !concours.equals(texte(donnees, "contest_code"))) throw new IOException(INDISPONIBLE);
        Probleme p = creer(lien, texte(donnees, "problem_name"), entier(donnees, "difficulty_rating"));
        tags(p, donnees.get("user_tags"));
        tags(p, donnees.get("computed_tags"));
        return p;
    }

    private Probleme atcoder(Lien lien) throws IOException, InterruptedException {
        String catalogue = sources.lire("atcoder.json", ATCODER + "problems.json");
        JsonArray taches = JsonParser.parseString(catalogue).getAsJsonArray();
        if (taches.isEmpty()) throw new IOException(INDISPONIBLE);
        for (JsonElement tache : taches) {
            JsonObject o = tache.getAsJsonObject();
            if (lien.code().equals(texte(o, "id")) && lien.concours().equals(texte(o, "contest_id"))) {
                String titre = texte(o, "name");
                if (titre == null || titre.isBlank()) titre = texte(o, "title");
                Probleme p = creer(lien, titre, null);
                tags(p, o.get("tags"));
                return p;
            }
        }
        throw new IOException(ABSENT);
    }

    private Probleme cses(Lien lien) throws IOException, InterruptedException {
        String catalogue = sources.lire("cses.html", "https://cses.fi/problemset/");
        var liens = Jsoup.parse(catalogue).select("ul.task-list li.task a[href^=/problemset/task/]");
        if (liens.isEmpty()) throw new IOException(INDISPONIBLE);
        for (Element a : liens) {
            if (!a.attr("href").replaceFirst("/$", "").equals("/problemset/task/" + lien.code())) continue;
            Probleme p = creer(lien, a.text(), null);
            Element categorie = a.closest("ul").previousElementSibling();
            if (categorie != null && categorie.is("h2") && !categorie.text().isBlank()) {
                p.getTags().add(categorie.text());
            }
            return p;
        }
        throw new IOException(ABSENT);
    }

    private static String texte(JsonObject o, String cle) {
        return o.get(cle) instanceof JsonPrimitive v && v.isString() ? v.getAsString().trim() : null;
    }

    private static Integer entier(JsonObject o, String cle) {
        if (!(o.get(cle) instanceof JsonPrimitive v)) return null;
        try {
            return Integer.valueOf(v.getAsString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void tags(Probleme p, JsonElement valeur) {
        if (valeur == null || !valeur.isJsonArray()) return;
        for (JsonElement e : valeur.getAsJsonArray()) {
            if (e instanceof JsonPrimitive v && v.isString()) {
                String tag = v.getAsString().trim();
                if (!tag.isEmpty() && !p.getTags().contains(tag)) p.getTags().add(tag);
            }
        }
    }
}
