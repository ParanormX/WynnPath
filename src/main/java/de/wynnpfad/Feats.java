package de.wynnpfad;

import com.google.gson.JsonObject;
import com.wynntils.core.components.Models;
import com.wynntils.models.profession.type.ProfessionType;

import java.util.ArrayList;
import java.util.List;

/**
 * Eigene Ziele mit Stufen, nur für den Spieler selbst. Die Zahlen kommen aus der offiziellen API (nach Klick), von
 * Wynntils und aus dem, was WynnPath selbst mitzählt. Copyright (c) 2026 WynnPath.
 */
public final class Feats {
    /** Kennung, Symbol, Englisch, Deutsch, Feld in der API (leer = selbst gezählt), fünf Stufen. */
    record Feat(String id, String icon, String en, String de, String field, long... steps) {}

    static final String[][] RANKS = {{"Bronze", "Bronze"}, {"Silver", "Silber"}, {"Gold", "Gold"}, {"Emerald", "Smaragd"}, {"Diamond", "Diamant"}};
    static final int[] COLORS = {0xFFCD7F4B, 0xFFC9D1DA, 0xFFFFD24A, 0xFF4FE38A, 0xFF7DE7FF};

    static final List<Feat> ALL = List.of(
            new Feat("level", "experience_bottle", "Total level", "Gesamtlevel", "totalLevel", 100, 300, 700, 1500, 3000),
            new Feat("quests", "writable_book", "Quests done", "Quests geschafft", "completedQuests", 25, 75, 150, 300, 600),
            new Feat("mobs", "iron_sword", "Mobs killed", "Mobs besiegt", "mobsKilled", 1000, 10_000, 50_000, 150_000, 500_000),
            new Feat("chests", "chest", "Chests found", "Truhen gefunden", "chestsFound", 50, 250, 1000, 4000, 10_000),
            new Feat("dungeons", "mossy_cobblestone", "Dungeons done", "Dungeons geschafft", "dungeons.total", 10, 50, 200, 600, 1500),
            new Feat("raids", "nether_star", "Raids done", "Raids geschafft", "raids.total", 5, 25, 100, 400, 1000),
            new Feat("guildraids", "beacon", "Guild raids done", "Gilden-Raids geschafft", "guildRaids.total", 5, 25, 100, 300, 800),
            new Feat("wars", "crossbow", "Wars fought", "Kriege gekämpft", "wars", 5, 50, 250, 1000, 5000),
            new Feat("lootruns", "compass", "Lootruns done", "Lootruns geschafft", "lootruns", 5, 25, 100, 300, 1000),
            new Feat("events", "bell", "World events done", "Welt-Events geschafft", "worldEvents", 10, 50, 250, 800, 2000),
            new Feat("caves", "pointed_dripstone", "Caves done", "Höhlen geschafft", "caves", 10, 40, 80, 200, 500),
            new Feat("jobs", "anvil", "Highest profession level", "Höchstes Berufslevel", "", 30, 60, 90, 110, 132),
            new Feat("alljobs", "smithing_table", "All profession levels together", "Alle Berufslevel zusammen", "", 100, 300, 600, 1000, 1500),
            new Feat("aspects", "dragon_breath", "Aspects collected", "Aspekte gesammelt", "", 5, 20, 50, 90, 140),
            new Feat("haul", "ender_chest", "Raid chests opened", "Raid-Kisten geöffnet", "", 5, 25, 100, 250, 600),
            new Feat("mounts", "saddle", "Best mount: all limits together", "Bestes Reittier: alle Grenzen zusammen", "", 80, 120, 160, 200, 240),
            new Feat("puzzles", "clock", "Puzzles solved", "Rätsel gelöst", "", 1, 5, 20, 50, 100));

    private Feats() {}

    /** Erreichte Stufen (0 bis 5). */
    public static int rank(long value, long... steps) {
        int n = 0;
        while (n < steps.length && value >= steps[n]) n++;
        return n;
    }

    /** Wert zu „a.b“ in den Spielerdaten, -1 wenn er fehlt. */
    public static long field(JsonObject data, String path) {
        JsonObject o = data;
        String[] part = path.split("\\.");
        for (int i = 0; i < part.length - 1; i++) o = Lookup.obj(o, part[i]);
        return Lookup.num(o, part[part.length - 1]);
    }

    /** Übernimmt die Zahlen aus der Spielerakte. Zahlen sinken nie: der höchste bekannte Wert bleibt. */
    static void take(JsonObject player) {
        JsonObject data = Lookup.obj(player, "globalData");
        if (data == null) return;
        for (Feat f : ALL) if (!f.field.isEmpty()) count(f.id, field(data, f.field));
    }

    static void count(String id, long value) {
        if (value > Store.state.feats.getOrDefault(id, 0L)) {
            Store.state.feats.put(id, value);
            Store.changed();
        }
    }

    /** Alles, was ohne Abfrage bekannt ist. */
    static void local() {
        count("puzzles", Store.state.puzzles);
        count("haul", Store.state.raidLoot.size());
        for (Stable.Own own : Store.state.mounts) if (own != null && own.limit != null) count("mounts", Stable.sum(own.limit));
        long aspects = 0;
        for (var all : EditorData.get().aspects.values()) for (EditorData.Aspect a : all) if (CollectScreen.tier(a.name) > 0) aspects++;
        count("aspects", aspects);
        if (!Game.playing()) return;
        long sum = 0;
        for (ProfessionType job : ProfessionType.values()) {
            int level = Models.Profession.getLevel(job);
            count("jobs", level);
            sum += level;
        }
        count("alljobs", sum);
    }

    static List<Feat> fresh() {
        List<Feat> out = new ArrayList<>();
        for (Feat f : ALL) if (rank(value(f), f.steps) > Store.state.featSeen.getOrDefault(f.id, 0)) out.add(f);
        return out;
    }

    static long value(Feat f) {
        return Store.state.feats.getOrDefault(f.id, 0L);
    }
}
