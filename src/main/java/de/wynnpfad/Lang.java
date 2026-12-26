package de.wynnpfad;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sprachen: jeder sichtbare Text steht als Paar (Englisch, Deutsch) an der Stelle, wo er gebraucht wird.
 * Französisch, Spanisch und Italienisch werden über den englischen Text nachgeschlagen
 * (assets/wynnpath/i18n/<code>.json, erzeugt von tools/i18n/build_lang.py). Texte mit eingesetzten Werten
 * stehen dort als Vorlage mit {} und werden einmal per Muster erkannt; das Ergebnis wird zwischengespeichert,
 * damit pro Bild nur ein Map-Zugriff bleibt. Fehlt eine Übersetzung, bleibt es Englisch.
 */
public final class Lang {
    private Lang() {}

    /** Reihenfolge der Knöpfe im Hub. */
    public static final String[] CODES = {"de", "en", "fr", "es", "it"};

    private static final Map<String, Table> TABLES = new HashMap<>();

    public static boolean de() {
        return "de".equals(Store.state.lang);
    }

    public static String t(String en, String german) {
        String code = Store.state.lang;
        if ("de".equals(code)) return german;
        if (code == null || "en".equals(code)) return en;
        Table table = TABLES.computeIfAbsent(code, Table::load);
        return table == null ? en : table.get(en);
    }

    private static final class Table {
        private final Map<String, String> exact;
        private final List<Pattern> patterns = new ArrayList<>();
        private final List<String> targets = new ArrayList<>();
        private final Map<String, String> cache = new LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                return size() > 1500;
            }
        };

        private Table(Map<String, String> exact) {
            this.exact = exact;
            for (Map.Entry<String, String> e : exact.entrySet()) {
                if (!e.getKey().contains("{}")) continue;
                String[] parts = e.getKey().split("\\{\\}", -1);
                StringBuilder regex = new StringBuilder("^");
                for (int i = 0; i < parts.length; i++) {
                    if (i > 0) regex.append("(.+?)");
                    regex.append(Pattern.quote(parts[i]));
                }
                patterns.add(Pattern.compile(regex.append('$').toString(), Pattern.DOTALL));
                targets.add(e.getValue());
            }
        }

        static Table load(String code) {
            try (InputStream in = Lang.class.getResourceAsStream("/assets/wynnpath/i18n/" + code + ".json")) {
                if (in == null) return null;
                Map<String, String> map = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8),
                        new TypeToken<Map<String, String>>() {}.getType());
                return new Table(map);
            } catch (Exception e) {
                return null;
            }
        }

        String get(String en) {
            String hit = exact.get(en);
            if (hit != null) return hit;
            String cached = cache.get(en);
            if (cached != null) return cached;
            String out = en;
            for (int i = 0; i < patterns.size(); i++) {
                Matcher m = patterns.get(i).matcher(en);
                if (!m.matches()) continue;
                String[] pieces = targets.get(i).split("\\{\\}", -1);
                StringBuilder b = new StringBuilder(pieces[0]);
                for (int g = 1; g < pieces.length; g++) b.append(m.group(Math.min(g, m.groupCount()))).append(pieces[g]);
                out = b.toString();
                break;
            }
            cache.put(en, out);
            return out;
        }
    }
}
