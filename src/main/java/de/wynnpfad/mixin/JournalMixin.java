package de.wynnpfad.mixin;

import com.wynntils.models.activities.type.ActivityInfo;
import com.wynntils.screens.activities.ContentBookHolder;
import com.wynntils.screens.activities.WynntilsContentBookScreen;
import com.wynntils.screens.activities.widgets.ContentBookActionWidget;
import com.wynntils.screens.activities.widgets.ContentBookScrollButton;
import com.wynntils.screens.activities.widgets.ContentBookWidget;
import com.wynntils.screens.base.widgets.SearchWidget;
import de.wynnpfad.Journal;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;

/** Unser Abenteuerbuch statt des Fensters von Wynntils; die Klicks verarbeitet weiter Wynntils. */
@Mixin(value = WynntilsContentBookScreen.class, remap = false)
public abstract class JournalMixin {
    @Shadow private List<List<ContentBookWidget>> contentBookWidgets;
    @Shadow @Final private Map<Integer, ContentBookActionWidget> contentBookActionWidgets;
    @Shadow private ActivityInfo trackedActivity;
    @Shadow private int currentPage;
    @Shadow private boolean scrollUpActive;
    @Shadow private boolean scrollDownActive;
    @Shadow private ContentBookScrollButton scrollUpButton;
    @Shadow private ContentBookScrollButton scrollDownButton;
    @Shadow private SearchWidget searchWidget;
    @Shadow @Final private ContentBookHolder holder;

    @Inject(method = "doRender", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$draw(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo info) {
        if (Journal.draw(g, (Screen) (Object) this, mouseX, mouseY, new Journal.View(contentBookWidgets.get(currentPage),
                contentBookActionWidgets.values(), trackedActivity, holder.inTutorial, scrollUpActive || currentPage > 0,
                scrollDownActive || currentPage < contentBookWidgets.size() - 1, scrollUpButton, scrollDownButton, searchWidget))) {
            info.cancel();
        }
    }
}
