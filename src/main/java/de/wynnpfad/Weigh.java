package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.items.items.game.GearItem;
import com.wynntils.models.stats.StatCalculator;
import com.wynntils.models.stats.type.StatActualValue;
import com.wynntils.models.stats.type.StatPossibleValues;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Wie gut sind die Würfe eines Teils? Die Gewichte kommen aus der eigenen Rechnung: Jeder Wert wird einmal auf den
 * schlechtesten und einmal auf den besten Wurf gestellt; je mehr sich der Build dadurch ändert, desto mehr zählt er.
 * Keine fremden Skalen. Copyright (c) 2026 WynnPath.
 */
public final class Weigh {
    /** Wonach gewichtet wird: Englisch, Deutsch. */
    static final String[][] SOURCES = {{"your build", "dein Build"}, {"all equal", "alle gleich"},
            {"damage only", "nur Schaden"}, {"survival", "Überleben"}, {"mana", "Mana"}};

    /** percent 0 bis 100 wie im Tooltip, weight = Anteil am Gesamtwert (alle zusammen 1, 0 = egal). */
    public record Part(String label, String unit, int value, int low, int high, double percent, double weight) {}

    public record Score(double total, List<Part> parts) {}

    private record Cached(String key, Score score) {}

    private static final Map<ItemStack, Cached> CACHE = new WeakHashMap<>();
    private static final Map<String, double[]> WEIGHTS = new HashMap<>();
    private static long budgetWindow;
    private static int budgetUsed;

    private Weigh() {}

    /** Wird dieses Teil bewertet (Einstellung: aus, nur Mythic, alles)? */
    private static boolean wanted(GearItem gear) {
        return Store.state.rate == 2 || Store.state.rate == 1 && gear.getGearTier().name().equals("MYTHIC");
    }

    private static String key(Data.Build build) {
        return Store.state.rateSource + "|" + (build == null ? "-" : build.id) + "|" + Game.luxury() + "|" + Lang.de();
    }

    /** Bewertung für Tooltip und Karte oder null. */
    static Score of(ItemStack stack) {
        return find(stack, false);
    }

    /** Für die Item-Hintergründe: höchstens drei neue Bewertungen je Bild, der Rest im nächsten. */
    static Score forSlot(ItemStack stack) {
        return find(stack, true);
    }

    private static Score find(ItemStack stack, boolean limited) {
        if (Store.state.rate == 0 || stack == null || stack.isEmpty() || !Game.playing()) return null;
        Data.Build build = Game.reference();
        String key = key(build);
        Cached hit = CACHE.get(stack);
        if (hit != null && hit.key().equals(key)) return hit.score();
        if (limited) {
            long now = System.nanoTime();
            if (now - budgetWindow > 16_000_000L) {
                budgetWindow = now;
                budgetUsed = 0;
            }
            if (budgetUsed++ >= 3) return hit == null ? null : hit.score();
        }
        Score score = null;
        var gear = Models.Item.asWynnItem(stack, GearItem.class);
        if (gear.isPresent() && wanted(gear.get())) score = compute(gear.get(), build);
        CACHE.put(stack, new Cached(key, score));
        return score;
    }

    /** Ohne Rücksicht auf die Einstellung „nur Mythic“ (für die Anzeige beim Identifizieren). */
    static Score compute(GearItem gear, Data.Build build) {
        Data.Item item = Data.items.get(gear.getName());
        if (item == null || gear.isUnidentified()) return null;
        List<StatActualValue> rolled = new ArrayList<>();
        List<StatPossibleValues> ranges = new ArrayList<>();
        for (StatActualValue value : gear.getIdentifications()) {
            StatPossibleValues range = gear.getItemInfo().getPossibleValues(value.statType());
            if (range == null || range.isPreIdentified() || range.range().isFixed()) continue;
            rolled.add(value);
            ranges.add(range);
        }
        if (rolled.isEmpty()) return null;
        int n = rolled.size();
        List<String> keys = new ArrayList<>();
        double[] low = new double[n];
        double[] high = new double[n];
        for (int i = 0; i < n; i++) {
            var type = rolled.get(i).statType();
            keys.add(type.getApiName());
            // Zauberkosten führt Wynntils umgedreht; hier zählt, was das Spiel anzeigt
            int sign = type.displayAsInverted() ? -1 : 1;
            low[i] = sign * ranges.get(i).range().low();
            high[i] = sign * ranges.get(i).range().high();
        }
        double[] weights = weights(item, keys, low, high, build, Game.luxury(), Store.state.rateSource);
        List<Part> parts = new ArrayList<>();
        double[] percent = new double[n];
        for (int i = 0; i < n; i++) {
            percent[i] = Math.max(0, Math.min(100, StatCalculator.getPercentage(rolled.get(i), ranges.get(i))));
            var type = rolled.get(i).statType();
            int sign = type.displayAsInverted() ? -1 : 1;
            parts.add(new Part(type.getDisplayName(), type.getUnit().getDisplayName(), sign * rolled.get(i).value(),
                    (int) Math.min(low[i], high[i]), (int) Math.max(low[i], high[i]), percent[i], weights[i]));
        }
        parts.sort((a, b) -> Double.compare(b.weight(), a.weight()));
        return new Score(total(weights, percent), parts);
    }

    /** Gewichteter Schnitt der Würfe in Prozent. */
    public static double total(double[] weights, double[] percent) {
        double sum = 0;
        for (int i = 0; i < weights.length; i++) sum += weights[i] * percent[i];
        return sum;
    }

    /** Anteil jedes Werts am Nutzen für den Build; Summe 1. Bringt keiner etwas, zählen alle gleich. */
    public static double[] weights(Data.Item item, List<String> keys, double[] low, double[] high, Data.Build build,
                                   boolean luxury, int source) {
        double[] even = new double[keys.size()];
        Arrays.fill(even, 1.0 / Math.max(1, keys.size()));
        if (source == 1) return even;
        Data.Build use = fitting(item, build);
        if (use == null) return even;
        String key = item.name + "|" + use.id + "|" + luxury + "|" + source + "|" + keys;
        double[] known = WEIGHTS.get(key);
        if (known != null) return known;
        if (WEIGHTS.size() > 600) WEIGHTS.clear();

        int level = Math.max(1, item.level);
        List<Judge.Gear> rest = new ArrayList<>();
        boolean skipped = false;
        for (String name : use.gear[Planner.bandIndex(level)][luxury ? 1 : 0]) {
            Data.Item other = name == null ? null : Data.items.get(name);
            if (other == null) continue;
            // Der Platz des Teils bleibt frei, bei Ringen nur einer
            if (!skipped && other.slot.equals(item.slot)) {
                skipped = true;
                continue;
            }
            rest.add(new Judge.Gear(other.ids, other));
        }
        int[] points = new int[5];
        Arrays.fill(points, Planner.skillBudget(level) / 5);
        Map<String, Integer> middle = new HashMap<>(item.ids);
        for (int i = 0; i < keys.size(); i++) middle.put(keys.get(i), (int) Math.round((low[i] + high[i]) / 2));
        double[] out = new double[keys.size()];
        double sum = 0;
        for (int i = 0; i < out.length; i++) {
            double[] worst = profile(rest, item, middle, keys.get(i), low[i], points, use, level);
            double[] best = profile(rest, item, middle, keys.get(i), high[i], points, use, level);
            for (Judge.Axis axis : Judge.Axis.values()) {
                int a = axis.ordinal();
                out[i] += importance(use, axis, source) * Math.abs(best[a] - worst[a]) / Math.max(1, Math.min(best[a], worst[a]));
            }
            sum += out[i];
        }
        if (sum <= 1e-9) out = even;
        else for (int i = 0; i < out.length; i++) out[i] /= sum;
        WEIGHTS.put(key, out);
        return out;
    }

    private static double[] profile(List<Judge.Gear> rest, Data.Item item, Map<String, Integer> middle, String key,
                                    double value, int[] points, Data.Build build, int level) {
        Map<String, Integer> stats = new HashMap<>(middle);
        stats.put(key, (int) Math.round(value));
        List<Judge.Gear> all = new ArrayList<>(rest);
        all.add(new Judge.Gear(stats, item));
        return Judge.profile(all, points, build, level);
    }

    private static double importance(Data.Build build, Judge.Axis axis, int source) {
        return switch (source) {
            case 2 -> axis == Judge.Axis.DAMAGE ? 1 : 0;
            case 3 -> axis == Judge.Axis.HEALTH ? 1 : axis == Judge.Axis.SUSTAIN ? 0.5 : 0;
            case 4 -> axis == Judge.Axis.MANA ? 1 : 0;
            // Wie im Vergleich: das Ziel des Builds zählt weit mehr als der Rest
            default -> Judge.weight(build, axis) * (axis == Judge.goal(build) ? 3 : 1);
        };
    }

    /** Der eigene Build; für Waffen anderer Klassen einer, der sie benutzt, sonst der erste der Klasse. */
    private static Data.Build fitting(Data.Item item, Data.Build own) {
        if (!Planner.isWeapon(item.slot)) return own != null ? own : Data.builds.isEmpty() ? null : Data.builds.get(0);
        String cls = BuildImport.classOf(item.slot);
        if (own != null && own.cls.equals(cls)) return own;
        Data.Build first = null;
        for (Data.Build b : Data.builds) {
            if (!b.cls.equals(cls)) continue;
            if (first == null) first = b;
            for (String[][] stage : b.gear) {
                for (String[] set : stage) if (item.name.equals(set[0])) return b;
            }
        }
        return first;
    }

    /** Rot über Gelb nach Grün, ab 95 % Türkis; im Farbschwäche-Modus mit dessen Farben. */
    public static int color(double percent) {
        if (percent >= 95) return Ui.CYAN;
        if (percent >= 70) return mix(Ui.YELLOW, Ui.GREEN, (percent - 70) / 25);
        if (percent >= 30) return mix(Ui.RED, Ui.YELLOW, (percent - 30) / 40);
        return Ui.RED;
    }

    static int mix(int a, int b, double part) {
        int out = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int from = a >> shift & 0xFF;
            int to = b >> shift & 0xFF;
            out = out << 8 | (int) Math.round(from + (to - from) * Math.max(0, Math.min(1, part)));
        }
        return out;
    }

    /** Überschrift der Bewertung, z. B. „Würfe 84 % (dein Build)“. */
    static String headline(Score score) {
        String[] source = SOURCES[Math.floorMod(Store.state.rateSource, SOURCES.length)];
        return Lang.t("Rolls ", "Würfe ") + Math.round(score.total()) + "% (" + Lang.t(source[0], source[1]) + ")";
    }

    /** Rechte Seite einer Zeile: Prozent oder Bereich, dazu das Gewicht. */
    static String detail(Part part) {
        String roll = Store.state.rateRange ? part.value() + " (" + part.low() + ".." + part.high() + ")"
                : Math.round(part.percent()) + "%";
        return roll + (part.weight() < 0.005 ? " · –" : " · ×" + Math.round(part.weight() * 100));
    }
}
