package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.Random;

/** Zwei kleine Rätsel für Wartezeiten. Der Stand bleibt, wenn man das Fenster schließt. Copyright (c) 2026 WynnPath. */
public final class PuzzleScreen extends Screen {
    private static final Random RANDOM = new Random();
    private static boolean numbers;

    private static boolean[] runes;
    private static int moves;

    private static int level;
    private static int[] task;
    private static int[] solved;
    private static int[] own;
    private static int[] notes;
    private static int chosen = -1;
    private static boolean noting;
    private static int mistakes;

    private final Screen parent;
    private final Ui.Frame frame = new Ui.Frame();

    PuzzleScreen(Screen parent) {
        super(Component.literal("WynnPath"));
        this.parent = parent;
        if (runes == null) newRunes();
    }

    private static void newRunes() {
        runes = Puzzle.runes(RANDOM);
        moves = 0;
    }

    private static void newNumbers() {
        int[][] made = Puzzle.numbers(Puzzle.HOLES[level], RANDOM);
        task = made[0];
        solved = made[1];
        own = task.clone();
        notes = new int[81];
        chosen = -1;
        mistakes = 0;
    }

    @Override
    public void onClose() {
        McUtils.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xB0000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        frame.start(mouseX, mouseY);
        int w = Math.min(340, width - 12);
        int x = (width - w) / 2;
        Ui.panel(g, x, 6, w, height - 12);
        int bx = x + 8;
        bx += Ui.button(g, font, frame, Lang.t("Runes", "Runen"), bx, 14, !numbers, () -> numbers = false) + 4;
        Ui.button(g, font, frame, Lang.t("Numbers", "Zahlen"), bx, 14, numbers, () -> {
            numbers = true;
            if (task == null) newNumbers();
        });
        String close = Lang.t("Close", "Schließen");
        Ui.button(g, font, frame, close, x + w - font.width(close) - 22, 14, false, this::onClose);
        if (numbers) drawNumbers(g, x + 8, w - 16);
        else drawRunes(g, x + 8, w - 16);
        frame.drawTooltip(g, font);
    }

    private void drawRunes(GuiGraphics g, int x, int w) {
        int y = Ui.paragraph(g, font, Lang.t("Put out every rune. A click switches the rune and its four neighbours.",
                "Lösche alle Runen. Ein Klick schaltet die Rune und ihre vier Nachbarn um."), x, 36, w, Ui.MUTED) + 4;
        int cell = Math.max(12, Math.min(34, (height - y - 44) / Puzzle.SIDE));
        int left = x + (w - cell * Puzzle.SIDE) / 2;
        boolean won = Puzzle.dark(runes);
        for (int i = 0; i < runes.length; i++) {
            int n = i;
            int cx = left + i % Puzzle.SIDE * cell;
            int cy = y + i / Puzzle.SIDE * cell;
            boolean hover = !won && frame.hover(cx, cy, cell - 2, cell - 2);
            g.fill(cx, cy, cx + cell - 2, cy + cell - 2, 0xFF000000);
            g.fill(cx + 1, cy + 1, cx + cell - 3, cy + cell - 3, runes[i] ? 0xFF6B4A12 : 0xFF26222C);
            int m = cell / 2 - 1;
            int c = runes[i] ? 0xFFFFD66B : 0xFF46404F;
            // Rautenförmige Rune
            for (int r = 0; r <= cell / 4; r++) {
                g.fill(cx + m - r, cy + m - (cell / 4 - r), cx + m + r + 1, cy + m - (cell / 4 - r) + 1, c);
                g.fill(cx + m - r, cy + m + (cell / 4 - r), cx + m + r + 1, cy + m + (cell / 4 - r) + 1, c);
            }
            if (hover) g.renderOutline(cx, cy, cell - 2, cell - 2, 0xFFFFFFFF);
            if (!won) {
                frame.click(cx, cy, cell - 2, cell - 2, () -> {
                    Puzzle.press(runes, n);
                    moves++;
                    if (Puzzle.dark(runes)) {
                        int best = Store.state.runeBest;
                        if (best == 0 || moves < best) Store.state.runeBest = moves;
                        Store.state.puzzles++;
                        Store.changed();
                        Notice.sound(2);
                    }
                });
            }
        }
        y += cell * Puzzle.SIDE + 5;
        int next = Ui.button(g, font, frame, Lang.t("New game", "Neues Spiel"), x, y, won, PuzzleScreen::newRunes);
        Ui.text(g, font, (won ? "§a✔ " + Lang.t("Solved! ", "Gelöst! ") : "") + "§f" + Lang.t("Moves: ", "Züge: ") + moves
                + (Store.state.runeBest > 0 ? " §7" + Lang.t("best ", "beste ") + Store.state.runeBest : ""), x + next + 8, y + 4, Ui.TEXT);
    }

    private static boolean done() {
        return java.util.Arrays.equals(own, solved);
    }

    private void drawNumbers(GuiGraphics g, int x, int w) {
        int y = 36;
        String[] names = {Lang.t("Easy", "Leicht"), Lang.t("Medium", "Mittel"), Lang.t("Hard", "Schwer")};
        int bx = x;
        for (int i = 0; i < names.length; i++) {
            int n = i;
            bx += Ui.button(g, font, frame, names[i], bx, y, level == i, () -> {
                level = n;
                newNumbers();
            }) + 3;
        }
        Ui.button(g, font, frame, Lang.t("Notes", "Notizen"), bx + 6, y, noting, () -> noting = !noting);
        y += 20;
        int cell = Math.max(11, Math.min(26, (height - y - 50) / 9));
        int left = x + (w - cell * 9) / 2;
        int picked = chosen >= 0 ? own[chosen] : 0;
        for (int i = 0; i < 81; i++) {
            int n = i;
            int col = i % 9;
            int row = i / 9;
            int cx = left + col * cell;
            int cy = y + row * cell;
            boolean fixed = task[i] != 0;
            boolean wrong = !fixed && own[i] != 0 && own[i] != solved[i];
            boolean line = chosen >= 0 && (chosen % 9 == col || chosen / 9 == row);
            g.fill(cx, cy, cx + cell, cy + cell, 0xFF000000);
            g.fill(cx + (col % 3 == 0 ? 2 : 1), cy + (row % 3 == 0 ? 2 : 1), cx + cell, cy + cell,
                    i == chosen ? 0xFF5B4A1C : picked != 0 && own[i] == picked ? 0xFF3F4A2C : line ? 0xFF38323F : 0xFF2A2630);
            if (own[i] != 0) {
                String s = String.valueOf(own[i]);
                Ui.text(g, font, s, cx + (cell - font.width(s)) / 2 + 1, cy + (cell - 7) / 2 + 1, wrong ? Ui.RED : fixed ? Ui.TEXT : Ui.CYAN);
            } else if (notes[i] != 0) {
                float scale = cell / 36f;
                for (int d = 1; d <= 9; d++) {
                    if ((notes[i] >> d & 1) != 0) Ui.big(g, font, String.valueOf(d), cx + 2 + (d - 1) % 3 * cell / 3, cy + 2 + (d - 1) / 3 * cell / 3, scale, Ui.MUTED);
                }
            }
            frame.click(cx, cy, cell, cell, () -> chosen = n);
        }
        y += cell * 9 + 5;
        int size = Math.min(18, w / 11);
        int kx = x + (w - size * 10) / 2;
        for (int d = 0; d <= 9; d++) {
            int digit = d;
            int cx = kx + (d == 0 ? 9 : d - 1) * size;
            Ui.row(g, cx, y, size - 2, 15, Ui.EDGE, false, frame.hover(cx, y, size - 2, 15));
            String s = d == 0 ? "×" : String.valueOf(d);
            Ui.text(g, font, s, cx + (size - 2 - font.width(s)) / 2, y + 4, Ui.TEXT);
            frame.click(cx, y, size - 2, 15, () -> put(digit));
        }
        y += 19;
        if (done()) {
            int next = Ui.button(g, font, frame, Lang.t("New game", "Neues Spiel"), x, y, true, PuzzleScreen::newNumbers);
            Ui.text(g, font, "§a✔ " + Lang.t("Solved! ", "Gelöst! ") + "§7" + Lang.t("Mistakes: ", "Fehler: ") + mistakes, x + next + 8, y + 4, Ui.TEXT);
        } else {
            Ui.text(g, font, Ui.cut(font, Lang.t("Click a field, then type 1 to 9. N: notes. Mistakes: ",
                    "Feld anklicken, dann 1 bis 9 tippen. N: Notizen. Fehler: ") + mistakes, w), x, y, Ui.MUTED);
        }
    }

    private static void put(int digit) {
        if (chosen < 0 || task[chosen] != 0 || done()) return;
        if (noting && digit > 0) {
            if (own[chosen] == 0) notes[chosen] ^= 1 << digit;
            return;
        }
        own[chosen] = own[chosen] == digit ? 0 : digit;
        if (own[chosen] != 0 && own[chosen] != solved[chosen]) mistakes++;
        if (!done()) return;
        Store.state.puzzles++;
        Store.changed();
        Notice.sound(2);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (!numbers) return super.charTyped(event);
        int c = event.codepoint();
        if (c >= '0' && c <= '9') put(c - '0');
        else if (c == 'n' || c == 'N') noting = !noting;
        else return super.charTyped(event);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (numbers && chosen >= 0) {
            int to = switch (event.key()) {
                case com.mojang.blaze3d.platform.InputConstants.KEY_LEFT -> chosen % 9 == 0 ? chosen : chosen - 1;
                case com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT -> chosen % 9 == 8 ? chosen : chosen + 1;
                case com.mojang.blaze3d.platform.InputConstants.KEY_UP -> chosen < 9 ? chosen : chosen - 9;
                case com.mojang.blaze3d.platform.InputConstants.KEY_DOWN -> chosen > 71 ? chosen : chosen + 9;
                default -> -1;
            };
            if (to >= 0) {
                chosen = to;
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        return event.button() == 0 && frame.press(event.x(), event.y()) || super.mouseClicked(event, twice);
    }
}
