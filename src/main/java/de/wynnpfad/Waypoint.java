package de.wynnpfad;

import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.render.RenderUtils;
import com.wynntils.utils.render.Texture;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.slf4j.LoggerFactory;

/**
 * Unser Wegpunkt-Zeichen, der Wegstern. Wynntils kennt für Wegpunkte nur seine eigenen Symbole; deshalb tragen
 * unsere einen sonst nie benutzten Platzhalter, den die Mixins beim Zeichnen gegen den Stern tauschen. Greift
 * ein Mixin nach einem Wynntils-Update nicht, bleibt der Platzhalter (ein Stern-Umriss) sichtbar.
 */
public final class Waypoint {
    public static final Texture PLACEHOLDER = Texture.BUILD_LOADOUTS_STAR_ICON_OUTLINE;
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("wynnpath", "textures/gui/waypoint.png");
    public static final String ICON_ID = "wynnpath:icon:waystar";
    public static final int SIZE = 17;

    private static volatile String name;
    private static boolean logged;

    private Waypoint() {}

    /** Merkt sich den Namen unseres gesetzten Wegpunkts, damit die Karte ihn erkennt. */
    public static void marked(String waypointName) {
        name = waypointName;
    }

    public static boolean isOurs(String waypointName) {
        return Store.state.ownIcons && name != null && name.equals(waypointName);
    }

    public static Identifier identifier(Texture texture) {
        if (!Store.state.ownIcons || texture != PLACEHOLDER) return texture.identifier();
        if (!logged) {
            logged = true;
            LoggerFactory.getLogger("wynnpath").info("WynnPath: eigenes Wegpunkt-Symbol aktiv");
        }
        return TEXTURE;
    }

    public static int width(Texture texture) {
        return Store.state.ownIcons && texture == PLACEHOLDER ? SIZE : texture.width();
    }

    public static int height(Texture texture) {
        return Store.state.ownIcons && texture == PLACEHOLDER ? SIZE : texture.height();
    }

    public static void draw(GuiGraphics g, Texture texture, CustomColor color, float x, float y,
                            float w, float h) {
        if (Store.state.ownIcons && texture == PLACEHOLDER) {
            RenderUtils.drawScalingTexturedRect(g, TEXTURE, color, x, y, w, h, SIZE, SIZE);
        } else {
            RenderUtils.drawScalingTexturedRect(g, texture, color, x, y, w, h);
        }
    }
}
