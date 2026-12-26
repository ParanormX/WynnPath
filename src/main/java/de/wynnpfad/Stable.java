package de.wynnpfad;

import com.google.gson.Gson;
import com.wynntils.core.components.Models;
import com.wynntils.models.containers.containers.MountFeederContainer;
import com.wynntils.models.items.items.game.MaterialItem;
import com.wynntils.models.items.items.game.MountItem;
import com.wynntils.models.mount.type.MountInfo;
import com.wynntils.models.mount.type.MountStat;
import com.wynntils.utils.mc.McUtils;
import com.wynntils.utils.type.CappedValue;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Eigene Reittiere: merkt sich die Werte aus den Tooltips im Inventar und im selbst geöffneten Gehege und plant
 * Futter, Ritte und Zeitrennen bis zum Ziel. Füttert und klickt nichts. Zahlen: wissen/reittier-futter.md.
 * Copyright (c) 2026 WynnPath.
 */
public final class Stable {
    /** Die acht Werte in der Reihenfolge von mounts.json. */
    public static final String[] STATS = {"Speed", "Acceleration", "Jump Height", "Energy", "Handling", "Toughness",
            "Boost", "Training"};
    static final int[] COLORS = {0xFFFFE14D, 0xFF55E6FF, 0xFFB8B8B8, 0xFF5BE35B, 0xFFFF6B6B, 0xFF9A9A9A, 0xFFC77DFF,
            0xFFFFAA33};
    public static final int BREED_SUM = 160;

    public static final class Food {
        public String name;
        public int level;
        public int[] add;
        /** Nur Kibble: Minuten laut Item, Plus auf alle Limits / Werte / Maxima, Energie. */
        public int minutes;
        public int limit;
        public int levels;
        public int max;
        public int energy;

        /** Was dieses Futter auf das Limit eines Werts gibt. */
        public int plus(int stat) {
            return add != null ? add[stat] : limit;
        }
    }

    public static final class Trial {
        public String name;
        public int level;
        public String mount;
        public String place;
        public String length;
        public String difficulty;
        public String quest;
        /** Sekunden für B, A, S, S+. */
        public int[] ranks;
        /** Belohnungen für B, A, S. */
        public List<List<String>> rewards;
        public int[] bonus;
        public int[] pos;
    }

    public static final class Table {
        public List<Food> materials;
        public List<Food> kibble;
        public List<Trial> trials;
    }

    /** Ein gesehenes Reittier. */
    public static final class Own {
        public String name;
        /** HORSE, WYVERN oder ADASAUR. */
        public String type;
        public String colors = "";
        public int potential;
        public int[] level = new int[8];
        public int[] limit = new int[8];
        public int[] max = new int[8];
        /** Maxima nur geschätzt (Tooltip im Inventar zeigt sie nicht)? */
        public boolean guess;
        public int energy;
        public int energyMax;
        public long seen;
        public boolean hidden;
        public boolean pinned;
        /** Werte, auf die der Plan zielt; leer = alle. */
        public Set<Integer> focus = new HashSet<>();
        /** Zeitrennen → Tag, an dem der Bonus abgehakt wurde. */
        public Map<String, String> trials = new LinkedHashMap<>();

        public int average() {
            return (sum(limit) + 7) / 8;
        }

        public int highest() {
            return Arrays.stream(level).max().orElse(0);
        }

        public String animal() {
            return type == null || type.isEmpty() ? "?" : type.charAt(0) + type.substring(1).toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static Table table;

    private Stable() {}

    public static Table table() {
        if (table == null) {
            try (var in = Stable.class.getResourceAsStream("/assets/wynnpath/mounts.json")) {
                table = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Table.class);
            } catch (java.io.IOException | RuntimeException e) {
                throw new IllegalStateException("mounts.json", e);
            }
        }
        return table;
    }

    /** Material oder Kibble nach Namen, sonst null. */
    public static Food food(String name) {
        if (name == null) return null;
        for (Food f : table().materials) if (f.name.equals(name)) return f;
        for (Food f : table().kibble) if (f.name.equals(name)) return f;
        return null;
    }

    public static int sum(int[] values) {
        return Arrays.stream(values).sum();
    }

    static String statName(int stat, String type) {
        return stat == 2 && "WYVERN".equals(type) ? "Altitude" : STATS[stat];
    }

    // ------------------------------------------------------------- Lesen

    private static int index(MountStat stat) {
        return switch (stat) {
            case SPEED -> 0;
            case ACCELERATION -> 1;
            case JUMP_HEIGHT, ALTITUDE -> 2;
            case ENERGY -> 3;
            case HANDLING -> 4;
            case TOUGHNESS -> 5;
            case BOOST -> 6;
            case TRAINING -> 7;
        };
    }

    /** Aus dem Client-Tick, zweimal je Sekunde: Inventar und das selbst geöffnete Gehege. */
    static void read() {
        if (!Game.playing()) return;
        try {
            Set<Own> used = new HashSet<>();
            if (inFeeder() && McUtils.screen() instanceof AbstractContainerScreen<?> screen) {
                var slots = screen.getMenu().slots;
                for (int i = 0; i < slots.size() - 36; i++) see(slots.get(i).getItem(), used);
            }
            var inventory = McUtils.player().getInventory();
            for (int i = 0; i < 36; i++) see(inventory.getItem(i), used);
        } catch (RuntimeException e) {
            // unbekannter Tooltip: dann bleibt der alte Stand
        }
    }

    static boolean inFeeder() {
        return Models.Container.getCurrentContainer() instanceof MountFeederContainer;
    }

    private static void see(ItemStack stack, Set<Own> used) {
        if (stack.isEmpty()) return;
        MountItem item = Models.Item.asWynnItem(stack, MountItem.class).orElse(null);
        if (item == null || item.getMountInfo() == null || item.getMountType() == null) return;
        MountInfo info = item.getMountInfo();
        Own now = new Own();
        now.name = item.getName();
        now.type = item.getMountType().name();
        now.potential = info.potential();
        now.colors = info.primaryColorInfo().displayName() + " / " + info.secondaryColorInfo().displayName();
        now.guess = info.estimatedMaxStats();
        CappedValue energy = info.currentEnergy();
        if (energy != null) {
            now.energy = energy.current();
            now.energyMax = energy.max();
        }
        info.stats().forEach((stat, value) -> {
            now.level[index(stat)] = value.current();
            now.limit[index(stat)] = value.max();
        });
        info.maxStats().forEach((stat, value) -> now.max[index(stat)] = value);
        if (sum(now.limit) == 0) return;
        Own known = remember(Store.state.mounts, now, item.isSummonItem() ? Set.of() : used);
        used.add(known);
    }

    /**
     * Ordnet einen gelesenen Stand einem bekannten Reittier zu oder legt ein neues an. Limits und Werte steigen nur,
     * das Potenzial ändert sich höchstens durch Golden Blend (+1 je Wert). used = in diesem Durchgang schon vergeben.
     */
    public static Own remember(List<Own> all, Own now, Set<Own> used) {
        Own best = null;
        int bestGap = Integer.MAX_VALUE;
        for (Own o : all) {
            if (used.contains(o) || !o.type.equals(now.type) || !o.name.equals(now.name) || !o.colors.equals(now.colors)) continue;
            int gap = now.potential - o.potential;
            if (gap < 0 || gap > 8) continue;
            boolean grows = true;
            for (int i = 0; i < 8; i++) grows &= now.limit[i] >= o.limit[i] && now.level[i] >= o.level[i];
            if (!grows) continue;
            gap += sum(now.limit) - sum(o.limit) + sum(now.level) - sum(o.level);
            if (gap < bestGap) {
                best = o;
                bestGap = gap;
            }
        }
        boolean same = best != null && bestGap == 0 && best.energy == now.energy && (best.guess == now.guess || now.guess);
        if (best == null) {
            best = now;
            all.add(now);
        } else if (!same) {
            best.level = now.level;
            best.limit = now.limit;
            // Genaue Maxima aus dem Gehege nicht durch geschätzte ersetzen
            if (!now.guess || best.guess || now.potential != best.potential) {
                best.max = now.max;
                best.guess = now.guess;
            }
            best.potential = now.potential;
            best.energy = now.energy;
            best.energyMax = now.energyMax;
        }
        if (!same || System.currentTimeMillis() - best.seen > 600_000) {
            best.seen = System.currentTimeMillis();
            Store.changed();
        }
        return best;
    }

    /** Angeheftete zuerst, dann nach Potenzial; ausgeblendete nur auf Wunsch. */
    public static List<Own> list(boolean withHidden) {
        return Store.state.mounts.stream().filter(o -> withHidden || !o.hidden)
                .sorted(Comparator.comparing((Own o) -> !o.pinned).thenComparing(o -> -o.potential)).toList();
    }

    /** Das Reittier, auf das sich Tooltips beziehen: angeheftet, sonst zuletzt gesehen. */
    static Own main() {
        Own best = null;
        for (Own o : Store.state.mounts) {
            if (o.hidden) continue;
            if (best == null || o.pinned && !best.pinned || o.pinned == best.pinned && o.seen > best.seen) best = o;
        }
        return best;
    }

    // ------------------------------------------------------------- Plan

    public static final int ALL = 0;
    public static final int BREED = 1;

    /** food = null: reiten, bis ein Wert count erreicht; sonst count Portionen, zusammen minutes, gain auf die Limits. */
    public record Step(Food food, int count, long minutes, int[] gain) {}

    public record Plan(List<Step> steps, long minutes, int feeds, int[] target, boolean done) {}

    /** Zielwerte der Limits: Maximum für alle bzw. nur für die gewählten Werte. */
    public static int[] target(Own o, int goal) {
        int[] out = o.limit.clone();
        for (int i = 0; i < 8; i++) {
            if (goal == BREED || o.focus.isEmpty() || o.focus.contains(i)) out[i] = Math.max(o.limit[i], o.max[i]);
        }
        return out;
    }

    private static boolean reached(int[] limit, int[] target, int goal) {
        if (goal == BREED && sum(limit) >= BREED_SUM) return true;
        for (int i = 0; i < 8; i++) if (limit[i] < target[i]) return false;
        return true;
    }

    /**
     * Schritt für Schritt das Futter mit dem größten Nutzen je Minute. Höhere Materialien gehen erst, wenn ein Wert
     * ihr Level erreicht hat; lässt ein Limit das zu, kommt vorher ein Ritt. kibble = höchste Stufe Hearty Kibble im
     * Plan (0 = keins). Näherung, kein Beweis für den kürzesten Weg.
     */
    public static Plan plan(Own o, int goal, int kibble) {
        int[] limit = o.limit.clone();
        int[] target = target(o, goal);
        int highest = o.highest();
        List<Step> steps = new ArrayList<>();
        long minutes = 0;
        int feeds = 0;
        List<Food> foods = new ArrayList<>(table().materials);
        for (Food f : table().kibble) {
            if (f.limit > 0 && f.limit <= kibble * 2) foods.add(f);
        }
        while (!reached(limit, target, goal) && feeds < 2000) {
            int top = Arrays.stream(limit).max().orElse(0);
            int next = highest;
            for (Food f : foods) if (f.level > next && f.level <= top) next = f.level;
            if (next > highest) {
                highest = next;
                steps.add(new Step(null, next, 0, new int[8]));
                continue;
            }
            int each = Math.max(Mount.MIN_AVG, Math.min(Mount.MAX_AVG, (sum(limit) + 7) / 8));
            Food best = null;
            double bestValue = 0;
            for (Food f : foods) {
                if (f.level > highest) continue;
                int gain = 0;
                for (int i = 0; i < 8; i++) gain += Math.max(0, Math.min(f.plus(i), target[i] - limit[i]));
                double value = gain / (double) Mount.minutes(each, f.add == null);
                // Bei gleichem Nutzen das niedrigere Material: leichter zu bekommen
                if (value > bestValue + 1e-9) {
                    best = f;
                    bestValue = value;
                }
            }
            if (best == null) break;
            int took = Mount.minutes(each, best.add == null);
            int[] gain = new int[8];
            for (int i = 0; i < 8; i++) {
                gain[i] = Math.max(0, Math.min(best.plus(i), o.max[i] - limit[i]));
                limit[i] += gain[i];
            }
            minutes += took;
            feeds++;
            Step last = steps.isEmpty() ? null : steps.get(steps.size() - 1);
            if (last != null && last.food() == best) {
                for (int i = 0; i < 8; i++) gain[i] += last.gain()[i];
                steps.set(steps.size() - 1, new Step(best, last.count() + 1, last.minutes() + took, gain));
            } else {
                steps.add(new Step(best, 1, took, gain));
            }
        }
        return new Plan(steps, minutes, feeds, target, reached(limit, target, goal));
    }

    /** Futter im Plan zusammengezählt, für Übersicht und Einkaufsliste. */
    public static Map<String, Integer> shopping(Plan plan) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (Step s : plan.steps()) if (s.food() != null) out.merge(s.food().name, s.count(), Integer::sum);
        return out;
    }

    /** "+31 Toughness, +11 Energy"; own = null: ohne Bezug auf ein Reittier. */
    public static String gains(int[] add, String type) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < 8; i++) if (add[i] > 0) order.add(i);
        order.sort(Comparator.comparingInt(i -> -add[i]));
        StringBuilder out = new StringBuilder();
        for (int i : order) out.append(out.length() == 0 ? "" : ", ").append("+").append(add[i]).append(" ").append(statName(i, type));
        return out.toString();
    }

    // ------------------------------------------------------------- Futter im Tooltip

    /** Zeilen unter Material und Kibble; leer, wenn es kein Futter ist. */
    static List<String> tip(ItemStack stack) {
        if (!Store.state.mountTip || stack == null || stack.isEmpty()) return List.of();
        MaterialItem material = Models.Item.asWynnItem(stack, MaterialItem.class).orElse(null);
        Food f;
        if (material != null) {
            f = food(material.getMaterialInfo().name());
        } else {
            String name = Items.plainName(stack);
            if (!name.contains("Kibble") && !name.equals("Nosweat Nuggets") && !name.equals("Golden Blend")) return List.of();
            f = food(name);
        }
        return f == null ? List.of() : tip(f, main());
    }

    public static List<String> tip(Food f, Own own) {
        List<String> out = new ArrayList<>();
        String type = own == null ? null : own.type;
        if (f.add != null) {
            out.add("§6" + Lang.t("Mount food: ", "Reittier-Futter: ") + "§f" + gains(f.add, type) + " §7" + Lang.t("limit", "Limit"));
        } else {
            List<String> does = new ArrayList<>();
            if (f.limit > 0) does.add("+" + f.limit + Lang.t(" to all limits", " auf alle Limits"));
            if (f.levels > 0) does.add("+" + f.levels + Lang.t(" to all levels", " auf alle Werte"));
            if (f.max > 0) does.add("+" + f.max + Lang.t(" to all maximums", " auf alle Maxima"));
            if (f.energy > 0) does.add("+" + f.energy + Lang.t(" energy", " Energie"));
            out.add("§6" + Lang.t("Mount food: ", "Reittier-Futter: ") + "§f" + String.join(", ", does));
        }
        if (own == null) return out;
        if (f.level > own.highest()) {
            out.add("§c" + own.name + Lang.t(": needs one stat at ", ": braucht einen Wert auf ") + f.level);
        } else if (f.add != null || f.limit > 0) {
            int[] real = new int[8];
            int all = 0;
            for (int i = 0; i < 8; i++) {
                real[i] = Math.max(0, Math.min(f.plus(i), own.max[i] - own.limit[i]));
                all += f.plus(i);
            }
            int used = sum(real);
            out.add(used == 0 ? "§8" + own.name + Lang.t(": nothing left to gain", ": bringt nichts mehr")
                    : (used * 4 >= all * 3 ? "§a" : "§e") + own.name + ": " + used + "/" + all
                    + Lang.t(" points count", " Punkte zählen"));
        }
        return out;
    }

    private static List<String> feeder = List.of();
    private static long feederAt;

    /** Neben dem offenen Gehege: was als Nächstes in den Feeder gehört. Nur Text, keine Klicks. */
    static void drawFeeder(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.client.gui.Font font,
                           net.minecraft.client.gui.screens.Screen screen, int left, int top) {
        if (!Store.state.mountTip || !(screen instanceof AbstractContainerScreen<?>) || !Game.playing() || !inFeeder()) return;
        int w = Math.min(left - 14, 190);
        if (w < 90) return;
        long now = System.currentTimeMillis();
        if (now - feederAt > 1000) {
            feederAt = now;
            feeder = next(main());
        }
        if (feeder.isEmpty()) return;
        int x = left - 8 - w;
        Ui.panel(g, x, top, w, feeder.size() * 11 + 10);
        for (int i = 0; i < feeder.size(); i++) Ui.text(g, font, Ui.cut(font, feeder.get(i), w - 12), x + 6, top + 6 + i * 11, Ui.TEXT);
    }

    /** Kurzfassung des Plans: die nächsten fünf Schritte. */
    public static List<String> next(Own o) {
        if (o == null) return List.of();
        Plan p = plan(o, Store.state.mountGoal, Store.state.mountTreat);
        List<String> out = new ArrayList<>();
        out.add("§6" + o.name + " §7" + sum(o.limit) + "/" + o.potential);
        for (Step s : p.steps()) {
            if (out.size() > 5) break;
            out.add(s.food() == null ? "§e" + Lang.t("Ride to level ", "Reiten bis Level ") + s.count()
                    : "§f" + s.count() + "× " + s.food().name + " §7" + Mount.brief(s.minutes()));
        }
        if (p.steps().isEmpty()) out.add("§a" + Lang.t("Goal reached", "Ziel erreicht"));
        if (canBreed(o)) out.add("§a" + Lang.t("Ready to breed", "Bereit zur Zucht"));
        return out;
    }

    // ------------------------------------------------------------- Zeitrennen

    static String today() {
        return LocalDate.now().toString();
    }

    static boolean doneToday(Own o, Trial t) {
        return today().equals(o.trials.get(t.name));
    }

    /** Punkte, die der Tagesbonus einem Limit noch bringt (höchstens bis zum Ziel). */
    public static int worth(Trial t, Own o, int goal) {
        if (o == null || !t.mount.equalsIgnoreCase(o.type)) return 0;
        int[] target = target(o, goal);
        int out = 0;
        for (int i = 0; i < 8; i++) out += Math.max(0, Math.min(t.bonus[i], target[i] - o.limit[i]));
        return out;
    }

    /** Zeitrennen, passende zuerst; ohne Reittier nach Level. mount = null: alle Arten. */
    public static List<Trial> trials(Own o, int goal, String mount) {
        return table().trials.stream().filter(t -> mount == null || t.mount.equalsIgnoreCase(mount))
                .sorted(Comparator.comparingInt((Trial t) -> -worth(t, o, goal)).thenComparingInt(t -> t.level)).toList();
    }

    // ------------------------------------------------------------- Zucht

    /** Bereit ab Durchschnitts-Limit 20, ohne Aufrunden. */
    public static boolean canBreed(Own o) {
        return sum(o.limit) >= BREED_SUM;
    }

    public static int difference(Own a, Own b) {
        int out = 0;
        for (int i = 0; i < 8; i++) out += Math.abs(a.limit[i] - b.limit[i]);
        return out;
    }

    /** Partner derselben Art, höchstes gemeinsames Mittel der Limits zuerst, bei Gleichstand der kleinere Abstand. */
    public static List<Own> partners(Own o) {
        return Store.state.mounts.stream().filter(p -> p != o && !p.hidden && p.type.equals(o.type))
                .sorted(Comparator.comparing((Own p) -> !canBreed(p)).thenComparing(p -> -sum(p.limit))
                        .thenComparing(p -> difference(o, p))).toList();
    }
}
