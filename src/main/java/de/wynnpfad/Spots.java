package de.wynnpfad;

import com.wynntils.core.components.Services;
import com.wynntils.models.marker.MarkerModel;
import com.wynntils.services.mapdata.attributes.impl.MapAttributesImpl;
import com.wynntils.services.mapdata.attributes.impl.MapLocationAttributesImpl;
import com.wynntils.services.mapdata.attributes.impl.MapVisibilityImpl;
import com.wynntils.services.mapdata.features.impl.MapLocationImpl;
import com.wynntils.services.mapdata.features.type.MapFeature;
import com.wynntils.services.mapdata.impl.MapCategoryImpl;
import com.wynntils.services.mapdata.impl.MapIconImpl;
import com.wynntils.services.mapdata.providers.builtin.BuiltInProvider;
import com.wynntils.services.mapdata.type.MapCategory;
import com.wynntils.services.mapdata.type.MapDataProvidedType;
import com.wynntils.services.mapdata.type.MapIcon;
import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.mc.McUtils;
import com.wynntils.utils.mc.type.Location;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Farm-Orte auf Minimap und Karte von Wynntils, und das Markieren als Ziel. Kein Mob-Radar, nur Orte. */
public final class Spots extends BuiltInProvider {
    private static final String CATEGORY = "wynnpath:farmspot";
    private static Spots instance;
    private static Location target;
    private static Data.Spot targetSpot;

    /** Der gesetzte Wegpunkt oder null. */
    public static Data.Spot target() {
        return targetSpot;
    }

    public static void register() {
        // Wegpunkte von Wynntils überleben den Neustart nicht, also auch unsere Markierung nicht
        Store.state.marked = "";
        instance = new Spots();
        Services.MapData.registerBuiltInProvider(instance);
    }

    /** Alle Orte einer Art: grind, hot, ing, mat, altar oder own. */
    public static List<Data.Spot> of(String kind) {
        if (kind.equals("own")) return Store.state.spots;
        return Data.spots.stream().filter(s -> s.kind.equals(kind)).toList();
    }

    public static boolean isMarked(Data.Spot spot) {
        return spot.key().equals(Store.state.marked);
    }

    /** Setzt Wynntils-Wegpunkt mit Lichtsäule auf den Ort. */
    public static void mark(Data.Spot spot) {
        unmark();
        target = new Location(spot.x, spot.y, spot.z);
        targetSpot = spot;
        Waypoint.marked(spot.name());
        MarkerModel.USER_WAYPOINTS_PROVIDER.addLocation(target, Waypoint.PLACEHOLDER, spot.name());
        Store.state.marked = spot.key();
        Store.changed();
        Game.say(Lang.t("Marked: ", "Markiert: ") + "§e" + spot.name() + "§f (" + spot.x + " " + spot.y + " "
                + spot.z + ")");
    }

    public static void unmark() {
        if (target != null) MarkerModel.USER_WAYPOINTS_PROVIDER.removeLocation(target);
        target = null;
        targetSpot = null;
        Waypoint.marked(null);
        Store.state.marked = "";
        Store.changed();
    }

    public static void addHere() {
        Data.Spot spot = new Data.Spot();
        spot.kind = "own";
        spot.name = Lang.t("My spot ", "Mein Spot ") + (Store.state.spots.size() + 1);
        spot.x = McUtils.player().getBlockX();
        spot.y = McUtils.player().getBlockY();
        spot.z = McUtils.player().getBlockZ();
        spot.level = Game.level();
        spot.exact = true;
        spot.why = "Saved by you at level " + spot.level + ".";
        spot.whyDe = "Von dir auf Level " + spot.level + " gespeichert.";
        Store.state.spots.add(spot);
        Store.changed();
        refresh();
        Game.say(Lang.t("Saved: ", "Gemerkt: ") + spot.name + " (" + spot.x + " " + spot.y + " " + spot.z + ")");
    }

    public static void remove(Data.Spot spot) {
        if (isMarked(spot)) unmark();
        Store.state.spots.remove(spot);
        Store.changed();
        refresh();
    }

    private static void refresh() {
        if (instance != null) instance.getFeatures().forEach(instance::notifyCallbacks);
    }

    @Override
    public String getProviderId() {
        return "wynnpath-spots";
    }

    @Override
    public Stream<MapFeature> getFeatures() {
        List<MapFeature> out = new ArrayList<>();
        List<Data.Spot> shown = new ArrayList<>(Store.state.spots);
        shown.addAll(of("grind"));
        shown.addAll(of("hot"));
        shown.addAll(of("altar"));
        int i = 0;
        for (Data.Spot s : shown) {
            String prefix = s.kind.equals("altar") ? Lang.t("Boss altar: ", "Boss-Altar: ") : "Farm: ";
            String level = s.level > 0 ? " (" + (s.exact ? "" : "~") + "Lv " + s.level
                    + (s.max > 0 ? "-" + s.max : "") + ")" : "";
            MapLocationAttributesImpl attributes = new MapLocationAttributesImpl(900, s.level > 0 ? s.level : null,
                    prefix + s.name() + level, null, null, null, null, Waypoint.ICON_ID,
                    new MapVisibilityImpl(0f, 100f, 3f), CustomColor.NONE, true, null);
            out.add(new MapLocationImpl("wynnpath:spot:" + (i++), CATEGORY, attributes, new Location(s.x, s.y, s.z)));
        }
        return out.stream();
    }

    @Override
    public Stream<MapCategory> getCategories() {
        MapAttributesImpl attributes = new MapAttributesImpl(900, null, null, null, null, null, null,
                Waypoint.ICON_ID, null, null, null, null, null, null, null);
        return Stream.of(new MapCategoryImpl(CATEGORY, Lang.t("WynnPath farm spots", "WynnPath Farm-Spots"),
                attributes));
    }

    @Override
    public Stream<MapIcon> getIcons() {
        try (InputStream in = Spots.class.getResourceAsStream("/assets/wynnpath/textures/gui/waypoint.png")) {
            return in == null ? Stream.empty() : Stream.of(new MapIconImpl(Waypoint.ICON_ID, in.readAllBytes()));
        } catch (IOException e) {
            return Stream.empty();
        }
    }

    @Override
    public void reloadData() {}
}
