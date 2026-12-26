package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.abilities.type.ShamanTotem;
import com.wynntils.models.profession.type.ProfessionType;
import com.wynntils.models.statuseffects.type.StatusEffect;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Eigene Anzeige am Bildschirm: Blöcke zum Ein- und Ausschalten (Raid, Haltbarkeit, Beruf, Einkaufsliste, Effekte,
 * Totems, FPS und Ping), jeder einzeln verschiebbar. Gerechnet wird viermal je Sekunde, gezeichnet nur Text.
 * Copyright (c) 2026 WynnPath.
 */
public final class Hud {
    /** Kennung, Englisch, Deutsch. */
    static final String[][] PARTS = {
            {"raid", "Raid time and room", "Raid-Zeit und Raum"},
            {"session", "Raids this session and per hour", "Raids dieser Sitzung und pro Stunde"},
            {"wear", "Low durability", "Niedrige Haltbarkeit"},
            {"jobs", "Profession after gathering or crafting", "Beruf nach dem Sammeln oder Herstellen"},
            {"wants", "Shopping list", "Einkaufsliste"},
            {"effects", "Potions, scrolls and effects", "Tränke, Schriftrollen und Effekte"},
            {"totem", "Shaman totems", "Schamanen-Totems"},
            {"fight", "Blood Sorrow, Curse, Provoke, Radiance", "Blood Sorrow, Curse, Provoke, Radiance"},
            {"hunted", "Hunted mode (PvP)", "Gejagt-Modus (PvP)"},
            {"tps", "Server speed (TPS)", "Server-Takt (TPS)"},
            {"attacks", "Guild: announced attacks", "Gilde: angekündigte Angriffe"},
            {"war", "Guild war: tower and damage", "Gildenkrieg: Turm und Schaden"},
            {"fps", "FPS and ping", "FPS und Ping"}};

    private static Map<String, List<String>> blocks = Map.of();
    private static long at;
    private static ProfessionType lastJob;
    private static double lastXp;
    private static long jobAt;

    private Hud() {}

    static boolean on(String part) {
        return Store.state.hud.contains(part);
    }

    static void toggle(String part) {
        if (!Store.state.hud.remove(part)) Store.state.hud.add(part);
        at = 0;
        Store.changed();
    }

    static void draw(GuiGraphicsExtractor g, Font font, int screenW, int screenH) {
        if (!Game.playing() || McUtils.screen() instanceof HudScreen) return;
        if (!(McUtils.screen() instanceof MarkPlace)) Marks.draw(g, font, screenW, screenH);
        Notice.draw(g, font, screenW, screenH, false);
        if (Store.state.hud.isEmpty()) return;
        long now = System.currentTimeMillis();
        if (now - at > 250) {
            at = now;
            blocks = collect(false);
        }
        drawBlocks(g, font, blocks, screenW, screenH);
    }

    // ------------------------------------------------------------- Lage

    /** Linke obere Ecke eines Blocks aus seinem Anker (siehe Store.hudPos); bleibt immer ganz im Bild. */
    public static int[] corner(int[] pos, int w, int h, int screenW, int screenH) {
        int x = screenW * pos[0] / 1000 - (pos[2] == 1 ? w : pos[2] == 2 ? w / 2 : 0);
        int y = screenH * pos[1] / 1000;
        return new int[]{Math.max(3, Math.min(screenW - w - 3, x)), Math.max(3, Math.min(screenH - h - 3, y))};
    }

    /**
     * Anker zu einer Ecke. In der rechten Bildhälfte hält der Block seine rechte Kante, damit er bei längerem Text
     * nach innen wächst; center = Mitte halten (Einblendung).
     */
    public static int[] anchor(double x, double y, int w, int screenW, int screenH, boolean center) {
        int side = center ? 2 : x + w / 2.0 > screenW / 2.0 ? 1 : 0;
        double ax = x + (side == 1 ? w : side == 2 ? w / 2.0 : 0);
        return new int[]{promille(ax / screenW), promille(y / screenH), side};
    }

    private static int promille(double part) {
        return (int) Math.round(Math.max(0, Math.min(1, part)) * 1000);
    }

    /** Ecke des Blocks: eigener Platz, sonst der Vorschlag. */
    static int[] place(String id, int w, int h, int screenW, int screenH, int[] fallback) {
        return corner(Store.state.hudPos.getOrDefault(id, fallback), w, h, screenW, screenH);
    }

    /**
     * Zeichnet alle Blöcke und gibt je Block {x, y, Breite, Höhe} zurück. Blöcke ohne eigenen Platz stehen
     * untereinander an der gemeinsamen Stelle.
     */
    static Map<String, int[]> drawBlocks(GuiGraphicsExtractor g, Font font, Map<String, List<String>> all,
                                         int screenW, int screenH) {
        Map<String, int[]> out = new LinkedHashMap<>();
        int stackY = screenH * Store.state.hudY / 1000;
        for (var e : all.entrySet()) {
            List<String> text = e.getValue();
            if (text.isEmpty()) continue;
            int w = 0;
            for (String line : text) w = Math.max(w, font.width(line));
            int h = text.size() * 11;
            int[] pos = Store.state.hudPos.get(e.getKey());
            int[] xy;
            if (pos != null) {
                xy = corner(pos, w, h, screenW, screenH);
            } else {
                xy = corner(new int[]{Store.state.hudX, 0, 0}, w, h, screenW, screenH);
                xy[1] = Math.max(3, Math.min(screenH - h - 3, stackY));
                stackY = xy[1] + h + 4;
            }
            drawBlock(g, font, text, xy[0], xy[1], w, h, screenW);
            out.put(e.getKey(), new int[]{xy[0], xy[1], w, h});
        }
        return out;
    }

    private static void drawBlock(GuiGraphicsExtractor g, Font font, List<String> text, int x, int y, int w, int h,
                                  int screenW) {
        // In der rechten Bildschirmhälfte rechtsbündig
        boolean right = x + w / 2 > screenW / 2;
        g.fill(x - 3, y - 2, x + w + 3, y + h, 0x78000000);
        g.fill(right ? x + w + 2 : x - 3, y - 2, right ? x + w + 3 : x - 2, y + h, Ui.GOLD);
        for (int i = 0; i < text.size(); i++) {
            String line = text.get(i);
            g.text(font, line, right ? x + w - font.width(line) : x, y + i * 11, 0xFFFFFFFF, true);
        }
    }

    // ------------------------------------------------------------- Inhalt

    /** Die aktuellen Zeilen je Block; sample = Beispielzeilen für das Verschieben. */
    static Map<String, List<String>> collect(boolean sample) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (String[] part : PARTS) {
            if (!on(part[0])) continue;
            try {
                List<String> lines = sample ? example(part[0]) : lines(part[0]);
                if (!lines.isEmpty()) out.put(part[0], lines.stream().map(Ui::tint).toList());
            } catch (RuntimeException e) {
                // Eine Quelle ohne Daten darf die anderen Blöcke nicht mitreißen
            }
        }
        return out;
    }

    private static List<String> example(String part) {
        return switch (part) {
            case "raid" -> List.of("§eNOG §f3:12 §7/ 5:19", "§7Slimey Platform §f0:41");
            case "session" -> List.of("§eRaids §f4 · 3.1" + Lang.t(" per hour", " pro Stunde"));
            case "wear" -> List.of("§f" + Lang.t("Durability", "Haltbarkeit") + " §e24%");
            case "jobs" -> List.of("§f" + Lang.t("Mining", "Bergbau") + " 57 §a63%");
            case "wants" -> List.of("§6" + Lang.t("Shopping list", "Einkaufsliste"), "§fAeolipile §e3/12");
            case "effects" -> List.of("§f" + Lang.t("Potion", "Trank") + " §a2:40");
            case "totem" -> List.of("§fTotem 1 §a12s");
            case "fight" -> List.of("§bCurse §f3.2s", "§6Radiance §a5.4s" + Lang.t(" active", " aktiv"));
            case "tps" -> List.of("§a19.8 §fTPS");
            case "attacks" -> List.of("§e4:12 §fRagni §aLow");
            case "war" -> List.of("§6Ragni §71:05", Lang.t("Tower EHP ", "Turm-EHP ") + "§b3.1M");
            case "hunted" -> List.of("§cPvP §7" + Lang.t("Hunted", "Gejagt"));
            default -> List.of("§f120 FPS §7· 38 ms");
        };
    }

    private static List<String> lines(String part) {
        return switch (part) {
            case "raid" -> Raids.hud();
            case "session" -> Raids.sessionHud();
            case "wear" -> wear();
            case "jobs" -> jobs();
            case "wants" -> Wants.hud(8);
            case "effects" -> effects();
            case "totem" -> totems();
            case "fight" -> Combat.hud();
            case "tps" -> View.tpsLine() == null ? List.of() : List.of(View.tpsLine());
            case "attacks" -> War.hudAttacks();
            case "war" -> War.hudWar();
            case "hunted" -> Combat.hunted() ? List.of("§cPvP §7" + Lang.t("Hunted", "Gejagt")) : List.of();
            default -> fps();
        };
    }

    /** Nur Teile unter 30 %, das schlechteste zuerst; sonst wäre der Block Dauerrauschen. */
    private static List<String> wear() {
        int limit = Math.max(30, Store.state.durabilityAt);
        return Wear.seen().stream().filter(w -> w.percent() <= limit).sorted(Comparator.comparingInt(Wear.Worn::percent))
                .limit(4).map(w -> "§f" + w.name() + " " + (w.percent() <= Store.state.durabilityAt ? "§c" : "§e")
                        + w.percent() + "%").toList();
    }

    /** Der zuletzt benutzte Beruf, eine Minute lang nach dem letzten XP-Gewinn. */
    private static List<String> jobs() {
        ProfessionType job = Models.Profession.getLastProfessionXpGain().orElse(null);
        if (job == null) return List.of();
        double state = Models.Profession.getLevel(job) * 1000.0 + Models.Profession.getProgress(job);
        long now = System.currentTimeMillis();
        if (job != lastJob || state != lastXp) {
            lastJob = job;
            lastXp = state;
            jobAt = now;
        }
        if (now - jobAt > 60_000) return List.of();
        return List.of(Jobs.line(job));
    }

    private static List<String> effects() {
        List<StatusEffect> all = new ArrayList<>(Models.StatusEffect.getStatusEffects());
        // Ohne bekannte Restzeit ans Ende
        if (Store.state.effectSort) {
            all.sort(Comparator.comparingInt(e -> e.getDuration() < 0 ? Integer.MAX_VALUE : e.getDuration()));
        }
        List<String> hide = Chat.words(Store.state.effectHide);
        List<String> out = new ArrayList<>();
        for (StatusEffect e : all) {
            String name = Warn.name(e);
            if (name.isBlank() || Chat.hides(name, hide)) continue;
            String time = Chat.clean(e.getDisplayedTime().getStringWithoutFormatting()).replaceAll("[()]", "").trim();
            int left = e.getDuration();
            String color = left < 0 ? "§7" : left <= 20 ? "§c" : left <= 60 ? "§e" : "§a";
            out.add("§f" + name + " " + color + time);
            if (out.size() >= 10) break;
        }
        return out;
    }

    private static List<String> totems() {
        List<String> out = new ArrayList<>();
        for (ShamanTotem t : Models.ShamanTotem.getActiveTotems()) {
            if (t.getTime() < 0) continue;
            int left = Warn.left(t);
            out.add("§fTotem " + t.getTotemNumber() + " " + (left <= Store.state.warnTotemAt ? "§c" : "§a") + left + "s");
        }
        Combat.away().forEach((number, left) -> out.add("§fTotem " + number + " " + (left <= Store.state.warnTotemAt ? "§c" : "§a")
                + left + "s §7" + Lang.t("(out of sight)", "(außer Sicht)")));
        return out;
    }

    private static List<String> fps() {
        String line = "§f" + McUtils.mc().getFps() + " FPS";
        var connection = McUtils.mc().getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(McUtils.player().getUUID());
        if (info != null && info.getLatency() > 0) line += " §7· " + info.getLatency() + " ms";
        return List.of(line);
    }
}
