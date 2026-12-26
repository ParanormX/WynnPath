package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.containers.containers.personal.PersonalStorageContainer;
import com.wynntils.models.containers.type.ContainerBounds;
import com.wynntils.models.containers.type.PersonalStorageType;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Lagerbuch: merkt sich, was in den eigenen Lagern liegt (Bank, Charakter-Bank, Block-Bank, Bücherregal,
 * Sammelbeutel), sobald der Spieler eine Seite selbst öffnet. Es wird nichts angeklickt und keine Seite von
 * selbst umgeblättert; gelesen wird nur, was gerade offen auf dem Bildschirm liegt. Die Suche im Hub zeigt dann,
 * auf welcher Seite ein Item liegt. Copyright (c) 2026 WynnPath.
 */
public final class Storage {
    /** Ein Fund: wo (Lager, Seite) und wie viel. */
    public record Hit(String name, int count, String place, long seen) {}

    private static String lastPage;

    private Storage() {}

    /** Das offene Lager laut Wynntils oder null. */
    static PersonalStorageContainer open() {
        if (!(McUtils.screen() instanceof AbstractContainerScreen<?>)) return null;
        return Models.Container.getCurrentContainer() instanceof PersonalStorageContainer storage ? storage : null;
    }

    /** Schlüssel der gerade offenen Seite oder null. */
    static String openKey() {
        PersonalStorageContainer storage = open();
        if (storage == null) return null;
        int page = Models.Bank.getCurrentPage();
        return page <= 0 ? null : key(storage.getPersonalStorageType(), page);
    }

    private static String pendingKey;
    private static ItemStack[] pending;
    private static ItemStack[] stored;

    /**
     * Aus dem Client-Tick (alle 2 Ticks): liest die offene Lagerseite, wenn sich etwas geändert hat. Übernommen wird
     * erst, was zweimal hintereinander gleich war, damit beim Umblättern nichts auf der falschen Seite landet.
     */
    public static void read() {
        PersonalStorageContainer storage = open();
        String key = storage == null ? null : openKey();
        if (key == null) {
            lastPage = null;
            pendingKey = null;
            return;
        }
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) McUtils.screen();
        ContainerBounds bounds = storage.getBounds();
        int cols = bounds.endCol() - bounds.startCol() + 1;
        int rows = bounds.endRow() - bounds.startRow() + 1;
        int slots = screen.getMenu().slots.size() - 36;
        ItemStack[] now = new ItemStack[cols * rows];
        for (int i = 0; i < now.length; i++) {
            int slot = (bounds.startRow() + i / cols) * 9 + bounds.startCol() + i % cols;
            now[i] = slot < 0 || slot >= slots ? ItemStack.EMPTY : screen.getMenu().getSlot(slot).getItem();
        }
        if (key.equals(lastPage) && same(now, stored)) return;
        if (!key.equals(pendingKey) || !same(now, pending)) {
            pendingKey = key;
            pending = copy(now);
            return;
        }
        lastPage = key;
        stored = pending;
        pendingKey = null;

        Map<String, Integer> counted = new TreeMap<>();
        for (ItemStack stack : stored) {
            String name = name(stack);
            if (name != null) counted.merge(name, stack.getCount(), Integer::sum);
        }
        List<Store.Stored> list = new ArrayList<>();
        counted.forEach((name, count) -> {
            Store.Stored s = new Store.Stored();
            s.name = name;
            s.count = count;
            list.add(s);
        });
        Store.Page page = new Store.Page();
        page.items = list;
        page.time = System.currentTimeMillis();
        Store.state.storage.put(key, page);
        Store.changed();
        BankBook.put(key, stored, cols);
    }

    private static boolean same(ItemStack[] a, ItemStack[] b) {
        if (b == null || a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (!ItemStack.matches(a[i], b[i])) return false;
        return true;
    }

    private static ItemStack[] copy(ItemStack[] from) {
        ItemStack[] out = new ItemStack[from.length];
        for (int i = 0; i < from.length; i++) out[i] = from[i].copy();
        return out;
    }

    /** Schlüssel einer Seite. Die Charakter-Bank gehört zum Charakter, alles andere zum Konto. */
    static String key(PersonalStorageType type, int page) {
        String owner = type == PersonalStorageType.CHARACTER_BANK ? Game.characterId() : "account";
        if (owner == null || owner.isBlank()) return null;
        return type.name() + "|" + owner + "|" + page;
    }

    /** Lesbarer Name eines Items ohne Farbcodes und ohne Zeichen aus dem Spiel-eigenen Schriftsatz. */
    static String name(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        String name = Items.of(stack).map(Items.Info::name).orElse(null);
        if (name == null) name = stack.getHoverName().getString();
        StringBuilder out = new StringBuilder();
        boolean skip = false;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (skip) {
                skip = false;
                continue;
            }
            if (c == '§') {
                skip = true;
                continue;
            }
            if (Character.isSurrogate(c) || (c >= '\uE000' && c <= '\uF8FF')) continue;
            out.append(c);
        }
        String clean = out.toString().replaceAll("\\s+", " ").trim();
        return clean.isEmpty() ? null : clean;
    }

    public static String placeName(String key) {
        String[] part = key.split("\\|");
        if (part.length < 3) return key;
        String type = switch (part[0]) {
            case "ACCOUNT_BANK" -> Lang.t("Bank", "Bank");
            case "CHARACTER_BANK" -> Lang.t("Character bank", "Charakter-Bank");
            case "BLOCK_BANK" -> Lang.t("Block bank", "Block-Bank");
            case "BOOKSHELF" -> Lang.t("Bookshelf", "Bücherregal");
            case "MISC_BUCKET" -> Lang.t("Misc bucket", "Sammelbeutel");
            default -> part[0];
        };
        return type + " · " + Lang.t("page ", "Seite ") + part[2];
    }

    /** Gilt die Seite für den aktuellen Charakter (Charakter-Banken anderer Charaktere ausblenden)? */
    private static boolean mine(String key) {
        String[] part = key.split("\\|");
        return part.length < 3 || !part[0].equals("CHARACTER_BANK") || part[1].equals(Game.characterId());
    }

    /** Sucht in allen gemerkten Seiten und im Inventar. Leere Suche: nichts. */
    public static List<Hit> search(String query) {
        String q = query.toLowerCase(Locale.ROOT).trim();
        List<Hit> out = new ArrayList<>();
        if (q.isEmpty()) return out;
        for (Map.Entry<String, Store.Page> e : Store.state.storage.entrySet()) {
            if (!mine(e.getKey())) continue;
            for (Store.Stored s : e.getValue().items) {
                if (s.name.toLowerCase(Locale.ROOT).contains(q)) {
                    out.add(new Hit(s.name, s.count, placeName(e.getKey()), e.getValue().time));
                }
            }
        }
        if (Game.playing()) {
            Map<String, Integer> inv = new TreeMap<>();
            var inventory = McUtils.player().getInventory();
            for (int i = 0; i < 36; i++) {
                ItemStack stack = inventory.getItem(i);
                String name = name(stack);
                if (name != null && name.toLowerCase(Locale.ROOT).contains(q)) inv.merge(name, stack.getCount(), Integer::sum);
            }
            inv.forEach((n, c) -> out.add(new Hit(n, c, Lang.t("Inventory", "Inventar"), System.currentTimeMillis())));
        }
        out.sort(Comparator.comparing(Hit::name).thenComparing(Hit::place));
        return out;
    }

    /** Wie viele Seiten gemerkt sind (für den Hinweis im Hub). */
    public static int pages() {
        return (int) Store.state.storage.keySet().stream().filter(Storage::mine).count();
    }

    /** Wie oft ein Item (genauer Name) in den gemerkten Lagern und im Inventar liegt; where bekommt die Fundorte. */
    public static int count(String item, List<String> where) {
        int total = 0;
        for (Hit h : search(item)) {
            if (!h.name().equalsIgnoreCase(item)) continue;
            total += h.count();
            if (where != null) where.add(h.place() + " ×" + h.count());
        }
        return total;
    }

    public static void forget() {
        Store.state.storage.clear();
        BankBook.clear();
        Store.changed();
    }
}
