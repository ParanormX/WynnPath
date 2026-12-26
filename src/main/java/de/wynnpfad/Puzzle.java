package de.wynnpfad;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Logik der beiden Rätsel für Wartezeiten: Runenfeld (5×5) und Zahlenfeld (9×9). Copyright (c) 2026 WynnPath. */
public final class Puzzle {
    public static final int SIDE = 5;
    /** Offene Felder je Schwierigkeit. */
    static final int[] HOLES = {36, 44, 50};

    private Puzzle() {}

    // ------------------------------------------------------------- Runenfeld

    /** Schaltet die Rune und ihre vier Nachbarn um. */
    public static void press(boolean[] field, int at) {
        int x = at % SIDE;
        int y = at / SIDE;
        flip(field, x, y);
        flip(field, x - 1, y);
        flip(field, x + 1, y);
        flip(field, x, y - 1);
        flip(field, x, y + 1);
    }

    private static void flip(boolean[] field, int x, int y) {
        if (x >= 0 && y >= 0 && x < SIDE && y < SIDE) field[y * SIDE + x] ^= true;
    }

    public static boolean dark(boolean[] field) {
        for (boolean lit : field) if (lit) return false;
        return true;
    }

    /** Aus zufälligen Zügen gebaut, daher immer lösbar. */
    public static boolean[] runes(Random random) {
        boolean[] field = new boolean[SIDE * SIDE];
        while (dark(field)) {
            for (int i = 0; i < field.length; i++) if (random.nextInt(5) < 2) press(field, i);
        }
        return field;
    }

    // ------------------------------------------------------------- Zahlenfeld

    /** Zahlen, die an dieser Stelle noch in Zeile, Spalte und Block passen, als Bits 1 bis 9. */
    public static int free(int[] grid, int at) {
        int used = 0;
        int row = at / 9;
        int col = at % 9;
        for (int i = 0; i < 9; i++) {
            used |= 1 << grid[row * 9 + i] | 1 << grid[i * 9 + col]
                    | 1 << grid[(row / 3 * 3 + i / 3) * 9 + col / 3 * 3 + i % 3];
        }
        return ~used & 0x3FE;
    }

    /** Zählt Lösungen bis zur Grenze; mit random wird die erste gefundene Lösung in grid stehen gelassen. */
    private static int solve(int[] grid, int limit, Random random) {
        int best = -1;
        int bestFree = 0;
        for (int i = 0; i < 81; i++) {
            if (grid[i] != 0) continue;
            int f = free(grid, i);
            if (best < 0 || Integer.bitCount(f) < Integer.bitCount(bestFree)) {
                best = i;
                bestFree = f;
            }
        }
        if (best < 0) return 1;
        List<Integer> digits = new ArrayList<>();
        for (int d = 1; d <= 9; d++) if ((bestFree >> d & 1) != 0) digits.add(d);
        if (random != null) Collections.shuffle(digits, random);
        int found = 0;
        for (int d : digits) {
            grid[best] = d;
            found += solve(grid, limit - found, random);
            if (random != null && found > 0) return found;
            if (found >= limit) break;
        }
        grid[best] = 0;
        return found;
    }

    public static int solutions(int[] grid, int limit) {
        return solve(grid.clone(), limit, null);
    }

    /** {Aufgabe, Lösung}: genau eine Lösung, höchstens so viele offene Felder wie gewünscht. */
    public static int[][] numbers(int holes, Random random) {
        int[] full = new int[81];
        solve(full, 1, random);
        int[] task = full.clone();
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < 81; i++) order.add(i);
        Collections.shuffle(order, random);
        int open = 0;
        for (int at : order) {
            if (open >= holes) break;
            int was = task[at];
            task[at] = 0;
            if (solutions(task, 2) == 1) open++;
            else task[at] = was;
        }
        return new int[][]{task, full};
    }
}
