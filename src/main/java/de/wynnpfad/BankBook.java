package de.wynnpfad;

import com.mojang.serialization.DynamicOps;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Bilder der Lagerseiten: merkt sich zu jeder Seite, die der Spieler selbst geöffnet hat, welches Item auf welchem
 * Platz lag. Gespeichert in config/wynnpath-bank.nbt, getrennt von den Einstellungen, weil Item-Daten groß sind.
 * Copyright (c) 2026 WynnPath.
 */
public final class BankBook {
    /** Eine Seite: Items zeilenweise, Spaltenzahl, Zeitpunkt. */
    public static final class Page {
        public final ItemStack[] items;
        public final int cols;
        public final long time;
        private String[] words;

        public Page(ItemStack[] items, int cols, long time) {
            this.items = items;
            this.cols = Math.max(1, cols);
            this.time = time;
        }

        public int rows() {
            return (items.length + cols - 1) / cols;
        }

        public int filled() {
            int n = 0;
            for (ItemStack s : items) if (!s.isEmpty()) n++;
            return n;
        }

        private Map<String, Integer> bags;

        /** Crafter-Taschen dieser Seite: „Raid · Stufe“ → Anzahl, einmal gerechnet. */
        Map<String, Integer> bags() {
            if (bags == null) {
                Map<String, Integer> out = new java.util.TreeMap<>();
                for (ItemStack s : items) {
                    String bag = Bags.of(s);
                    if (bag != null) out.merge(bag, s.getCount(), Integer::sum);
                }
                bags = out;
            }
            return bags;
        }

        /** Suchtext je Platz (Name, Art, Seltenheit), einmal gerechnet. */
        String[] words() {
            if (words == null) {
                String[] out = new String[items.length];
                for (int i = 0; i < items.length; i++) out[i] = searchText(Storage.name(items[i]));
                words = out;
            }
            return words;
        }
    }

    private static final Map<String, Page> PAGES = new HashMap<>();
    private static final Map<String, CompoundTag> ENCODED = new HashMap<>();
    private static boolean loaded;
    private static boolean dirty;
    private static CompletableFuture<Void> writing = CompletableFuture.completedFuture(null);

    private BankBook() {}

    /** Name plus Art und Seltenheit, damit auch „ring“ oder „mythic“ etwas findet. */
    public static String searchText(String name) {
        if (name == null) return "";
        Data.Item item = Data.items.get(name);
        String extra = item == null ? "" : " " + item.slot + " " + Ui.slotName(item.slot) + " " + item.tier;
        return (name + extra).toLowerCase(Locale.ROOT);
    }

    private static Path file() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("wynnpath-bank.nbt");
    }

    private static RegistryOps<Tag> ops() {
        return McUtils.mc().level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
    }

    public static Page page(String key) {
        load();
        return PAGES.get(key);
    }

    static java.util.Set<String> keys() {
        load();
        return PAGES.keySet();
    }

    static void put(String key, ItemStack[] items, int cols) {
        load();
        if (McUtils.mc().level == null) return;
        Page page = new Page(items, cols, System.currentTimeMillis());
        PAGES.put(key, page);
        ENCODED.put(key, encode(page, ops()));
        dirty = true;
    }

    static void clear() {
        load();
        PAGES.clear();
        ENCODED.clear();
        dirty = true;
        save();
    }

    public static CompoundTag encode(Page page, DynamicOps<Tag> ops) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("cols", page.cols);
        tag.putInt("size", page.items.length);
        tag.putLong("time", page.time);
        ListTag list = new ListTag();
        for (int i = 0; i < page.items.length; i++) {
            if (page.items[i].isEmpty()) continue;
            Tag item = ItemStack.CODEC.encodeStart(ops, page.items[i]).result().orElse(null);
            if (item == null) continue;
            CompoundTag entry = new CompoundTag();
            entry.putInt("s", i);
            entry.put("i", item);
            list.add(entry);
        }
        tag.put("items", list);
        return tag;
    }

    public static Page decode(CompoundTag tag, DynamicOps<Tag> ops) {
        int size = Math.max(0, Math.min(200, tag.getIntOr("size", 0)));
        ItemStack[] items = new ItemStack[size];
        java.util.Arrays.fill(items, ItemStack.EMPTY);
        ListTag list = tag.getListOrEmpty("items");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompoundOrEmpty(i);
            int slot = entry.getIntOr("s", -1);
            if (slot < 0 || slot >= size || entry.get("i") == null) continue;
            items[slot] = ItemStack.CODEC.parse(ops, entry.get("i")).result().orElse(ItemStack.EMPTY);
        }
        return new Page(items, tag.getIntOr("cols", 9), tag.getLongOr("time", 0));
    }

    /** Beim ersten Zugriff in der Welt laden (vorher fehlen die Item-Verzeichnisse). */
    private static void load() {
        if (loaded || McUtils.mc().level == null) return;
        loaded = true;
        Path file = file();
        if (!Files.exists(file)) return;
        try {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            RegistryOps<Tag> ops = ops();
            for (String key : root.keySet()) {
                CompoundTag tag = root.getCompoundOrEmpty(key);
                PAGES.put(key, decode(tag, ops));
                ENCODED.put(key, tag);
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("WynnPath: Bank-Übersicht nicht lesbar, sie wird neu angelegt: " + e);
        }
    }

    /** Schreibt im Hintergrund, nur wenn sich etwas geändert hat. */
    static void save() {
        if (!dirty || !writing.isDone()) return;
        dirty = false;
        CompoundTag root = new CompoundTag();
        ENCODED.forEach(root::put);
        Path file = file();
        writing = CompletableFuture.runAsync(() -> {
            try {
                Path tmp = file.resolveSibling("wynnpath-bank.nbt.tmp");
                NbtIo.writeCompressed(root, tmp);
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException | RuntimeException e) {
                System.err.println("WynnPath: Bank-Übersicht nicht gespeichert: " + e);
            }
        });
    }
}
