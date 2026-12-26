package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.profession.type.ProfessionType;

/** Berufe: Level, Fortschritt, Tempo und selbst gesetzte Ziele je Charakter. Copyright (c) 2026 WynnPath. */
public final class Jobs {
    static final int MAX = com.wynntils.models.profession.ProfessionModel.MAX_LEVEL;

    private Jobs() {}

    /** Beruf zu "weaponsmithing" usw., null bei Unbekanntem. */
    static ProfessionType type(String skill) {
        for (ProfessionType t : ProfessionType.values()) if (t.name().equalsIgnoreCase(skill)) return t;
        return null;
    }

    /** So viele Herstellungen eines Rezepts. */
    public record Step(Craft.Recipe recipe, long count) {}

    /**
     * Weg von Level from (done = Anteil, der davon schon geschafft ist) bis to mit immer dem besten Rezept dieser
     * Art. Überzählige XP gehen ins nächste Level mit. Nur Grund-XP, ohne Zutatenbonus.
     */
    public static java.util.List<Step> plan(String type, int from, double done, int to, int factor) {
        java.util.List<Craft.Recipe> all = Craft.recipes().get(type);
        java.util.List<Step> out = new java.util.ArrayList<>();
        double have = Craft.levelXp(from) * done;
        for (int level = from; level < to; level++) {
            Craft.Recipe best = all.get(0);
            for (Craft.Recipe r : all) if (r.from() <= level) best = r;
            double open = Craft.levelXp(level) - have;
            long count = open <= 0 ? 0 : (long) Math.ceil(open / (best.xp() * (double) factor));
            have = have + count * (double) best.xp() * factor - Craft.levelXp(level);
            if (count == 0) continue;
            Step last = out.isEmpty() ? null : out.get(out.size() - 1);
            if (last != null && last.recipe() == best) out.set(out.size() - 1, new Step(best, last.count() + count));
            else out.add(new Step(best, count));
        }
        return out;
    }

    private static final java.util.Map<ProfessionType, Double> GAINS = new java.util.EnumMap<>(ProfessionType.class);

    /** XP der letzten Handlung in diesem Beruf seit dem Spielstart, 0 wenn noch keine. */
    static double lastGain(ProfessionType job) {
        return GAINS.getOrDefault(job, 0.0);
    }

    /** XP, die nach dem Höchstlevel noch dazukamen (gezählt, seit WynnPath sie mitliest). */
    static double overflow(ProfessionType job) {
        return Store.state.jobOverflow.getOrDefault(key(job), 0.0);
    }

    /** Hört auf die XP-Meldungen von Wynntils. */
    public static final class Listener {
        @net.neoforged.bus.api.SubscribeEvent
        public void onXp(com.wynntils.models.profession.event.ProfessionXpGainEvent e) {
            ProfessionType job = e.getProfession();
            if (job == null || !(e.getGainedXpRaw() > 0)) return;
            GAINS.put(job, (double) e.getGainedXpRaw());
            if (Models.Profession.getLevel(job) < MAX) return;
            Store.state.jobOverflow.merge(key(job), (double) e.getGainedXpRaw(), Double::sum);
            Store.changed();
        }
    }

    /** "12,345 / 67,890 XP" im aktuellen Level oder die XP nach dem Höchstlevel; null, wenn unbekannt. */
    static String exact(ProfessionType job) {
        if (Models.Profession.getLevel(job) >= MAX) {
            return "§b+" + EditorScreen.number(overflow(job)) + " XP §7" + Lang.t("after the highest level (counted by WynnPath)",
                    "nach dem Höchstlevel (von WynnPath gezählt)");
        }
        var xp = Models.Profession.getXP(job);
        return xp == null || xp.max() <= 0 ? null : "§f" + EditorScreen.number(xp.current()) + " / " + EditorScreen.number(xp.max()) + " XP";
    }

    static String name(ProfessionType job) {
        return switch (job) {
            case WOODCUTTING -> Lang.t("Woodcutting", "Holzfällen");
            case MINING -> Lang.t("Mining", "Bergbau");
            case FISHING -> Lang.t("Fishing", "Fischen");
            case FARMING -> Lang.t("Farming", "Landwirtschaft");
            case ALCHEMISM -> Lang.t("Alchemism", "Alchemie");
            case ARMOURING -> Lang.t("Armouring", "Rüstungsbau");
            case COOKING -> Lang.t("Cooking", "Kochen");
            case JEWELING -> Lang.t("Jeweling", "Juwelierkunst");
            case SCRIBING -> Lang.t("Scribing", "Schreibkunst");
            case TAILORING -> Lang.t("Tailoring", "Schneiderei");
            case WEAPONSMITHING -> Lang.t("Weaponsmithing", "Waffenschmiede");
            case WOODWORKING -> Lang.t("Woodworking", "Holzbearbeitung");
        };
    }

    private static String key(ProfessionType job) {
        return Game.characterId() + "|" + job.name();
    }

    static int goal(ProfessionType job) {
        return Store.state.jobGoals.getOrDefault(key(job), 0);
    }

    /** Ziel ändern; unter dem aktuellen Level verschwindet es. */
    static void goal(ProfessionType job, int step) {
        int level = Models.Profession.getLevel(job);
        int old = goal(job);
        int now = old == 0 ? (level / 5 + 1) * 5 : old + step;
        if (now <= level) Store.state.jobGoals.remove(key(job));
        else Store.state.jobGoals.put(key(job), Math.min(MAX, now));
        Store.changed();
    }

    /** XP in der letzten Minute (gemessen von Wynntils), 0 wenn nichts kam. */
    static double perMinute(ProfessionType job) {
        var set = Models.Profession.getRawXpGainInLastMinute().get(job);
        if (set == null) return 0;
        double sum = 0;
        for (Float f : set) sum += f;
        return sum;
    }

    /** Minuten bis zum nächsten Level beim Tempo der letzten Minute, -1 = unbekannt. */
    static long minutesLeft(ProfessionType job) {
        double rate = perMinute(job);
        int need = Models.Profession.getXpPointsNeededToLevelUp(job);
        if (rate <= 0 || need <= 0) return -1;
        double open = need * (1 - Models.Profession.getProgress(job) / 100.0);
        return Math.max(1, Math.round(open / rate));
    }

    static String line(ProfessionType job) {
        int goal = goal(job);
        long left = minutesLeft(job);
        return "§f" + name(job) + " " + Models.Profession.getLevel(job) + (goal > 0 ? "§7/" + goal : "") + " §a"
                + (int) Models.Profession.getProgress(job) + "%" + (left > 0 ? " §7~" + left + " min" : "");
    }
}
