import java.util.Arrays;

/** Bank-Übersicht ohne Spiel: eine Seite mit Items speichern und unverändert wieder laden. */
public final class BankTest {
    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var ops = net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(
                net.minecraft.core.registries.BuiltInRegistries.REGISTRY)
                .createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        // Item-Grunddaten binden, das macht sonst das Laden einer Welt
        net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_INITIALIZERS
                .build(net.minecraft.data.registries.VanillaRegistries.createWorldLookup())
                .forEach(pending -> pending.apply());
        var items = new net.minecraft.world.item.ItemStack[45];
        Arrays.fill(items, net.minecraft.world.item.ItemStack.EMPTY);
        items[3] = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 17);
        items[44] = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK);
        items[44].set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                net.minecraft.network.chat.Component.literal("\u00a75Warp"));
        var tag = de.wynnpfad.BankBook.encode(new de.wynnpfad.BankBook.Page(items, 9, 77), ops);
        var back = de.wynnpfad.BankBook.decode(tag, ops);
        check(back.items.length == 45 && back.cols == 9 && back.rows() == 5 && back.time == 77 && back.filled() == 2,
                "Bank-Seite Maße");
        for (int i = 0; i < 45; i++) {
            check(net.minecraft.world.item.ItemStack.matches(items[i], back.items[i]), "Bank-Platz " + i);
        }
        System.out.println("Bank-Seite gespeichert und geladen: " + back.filled() + " Items");
    }
}
