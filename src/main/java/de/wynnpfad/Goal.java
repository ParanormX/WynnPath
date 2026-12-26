package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.activities.ActivityModel;
import com.wynntils.models.marker.type.MarkerInfo;
import com.wynntils.utils.mc.type.Location;

import java.util.ArrayList;
import java.util.List;

/**
 * Wohin der Spieler gerade will: das Ziel der verfolgten Quest (oder Höhle, Dungeon ...) und sein gesetzter Wegpunkt.
 * Beide Karten zeichnen genau diese Liste, damit ein Ziel nie nur in der Welt zu sehen ist. icon null = Wegstern.
 */
public record Goal(int x, int y, int z, String name, MapIcons.Icon icon) {
    /** Liegt der Wegpunkt so nah am Quest-Ziel, ist beides dasselbe und wird nur einmal gezeichnet. */
    private static final int SAME = 12;

    boolean quest() {
        return icon != null;
    }

    static List<Goal> all() {
        Data.Spot mark = Spots.target();
        Goal set = mark == null ? null : new Goal(mark.x, mark.y, mark.z, mark.name(), null);
        return merge(set, tracked());
    }

    static List<Goal> merge(Goal set, Goal quest) {
        List<Goal> out = new ArrayList<>(2);
        if (set != null && !(quest != null && set.near(quest))) out.add(set);
        if (quest != null) out.add(quest); // zuletzt, liegt also oben
        return out;
    }

    boolean near(Goal other) {
        return Math.hypot(x - other.x, z - other.z) <= SAME;
    }

    /** Für Tests: Quest und Wegpunkt am selben Ort nur einmal, sonst beide, die Quest oben. */
    public static String problems() {
        MapIcons.Icon icon = MapIcons.of("quest", "");
        Goal quest = new Goal(-1672, 41, -2083, "Quest", icon);
        Goal same = new Goal(-1672, 38, -2083, "Wegpunkt", null);
        Goal other = new Goal(0, 0, 0, "Wegpunkt", null);
        String out = "";
        if (!merge(same, quest).equals(List.of(quest))) out += "gleicher Ort doppelt; ";
        if (!merge(other, quest).equals(List.of(other, quest))) out += "zwei Orte; ";
        if (!merge(null, quest).equals(List.of(quest))) out += "nur Quest; ";
        if (!merge(other, null).equals(List.of(other))) out += "nur Wegpunkt; ";
        if (!merge(null, null).isEmpty()) out += "ohne Ziel; ";
        return out;
    }

    /** Ziel der verfolgten Aktivität, null wenn keine verfolgt wird oder sie keinen Ort nennt. */
    private static Goal tracked() {
        if (!Models.Activity.isTracking()) return null;
        // Über die Liste, denn getTrackedActivityLocation() wirft ohne Ziel eine Ausnahme; das genaue Ziel steht hinten
        MarkerInfo marker = ActivityModel.ACTIVITY_MARKER_PROVIDER.getMarkerInfos().reduce((a, b) -> b).orElse(null);
        Location at = marker == null ? null : marker.location();
        if (at == null) return null;
        return new Goal(at.x(), at.y(), at.z(), Models.Activity.getTrackedName(), WorldSigns.tracked(Models.Activity.getTrackedType()));
    }
}
