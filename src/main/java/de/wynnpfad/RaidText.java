package de.wynnpfad;

import com.wynntils.core.components.Managers;
import com.wynntils.core.consumers.functions.Function;
import com.wynntils.core.consumers.functions.FunctionManager;
import com.wynntils.core.consumers.functions.arguments.Argument;
import com.wynntils.core.consumers.functions.arguments.FunctionArguments;
import com.wynntils.models.raid.type.RaidInfo;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Raid-Buch als Platzhalter für die Text-Anzeigen von Wynntils, z. B. {wynnpath_raid_best("Nest of the Grootslangs")}.
 * Ohne Angabe gilt der laufende Raid, sonst alle zusammen. Den Namen bildet Wynntils aus dem Klassennamen.
 * Copyright (c) 2026 WynnPath.
 */
public final class RaidText {
    private RaidText() {}

    /** Meldet die Platzhalter bei Wynntils an; klappt es nicht, fehlt nur diese Zugabe. */
    static void register() {
        try {
            Method add = FunctionManager.class.getDeclaredMethod("registerFunction", Function.class);
            add.setAccessible(true);
            for (Function<?> f : List.of(new WynnpathRaidBestFunction(), new WynnpathRaidAverageFunction(),
                    new WynnpathRaidCountFunction(), new WynnpathRaidFailedFunction(), new WynnpathRaidSessionFunction(),
                    new WynnpathRaidRateFunction())) add.invoke(Managers.Function, f);
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.err.println("WynnPath: Raid-Platzhalter nicht angemeldet: " + e);
        }
    }

    private abstract static class Base extends Function<String> {
        @Override
        public FunctionArguments.Builder getArgumentsBuilder() {
            return new FunctionArguments.OptionalArgumentBuilder(List.of(new Argument<>("raid", String.class, "")));
        }

        @Override
        public String getValue(FunctionArguments arguments) {
            String raid = arguments.getArgument("raid").getStringValue();
            if (raid == null || raid.isBlank()) {
                RaidInfo now = com.wynntils.core.components.Models.Raid.getCurrentRaid();
                raid = now == null ? "" : now.getRaidKind().getRaidName();
            }
            return text(sum(raid));
        }

        abstract String text(Raids.Sum sum);
    }

    /** Ein Raid oder (leerer Name) alle zusammen; beste Zeit und Durchschnitt gibt es nur für einen Raid. */
    public static Raids.Sum sum(String raid) {
        var all = Raids.summary(0);
        if (!raid.isEmpty()) return all.getOrDefault(raid, new Raids.Sum(raid, 0, 0, 0, 0, 0));
        int done = 0;
        int failed = 0;
        for (Raids.Sum s : all.values()) {
            done += s.done();
            failed += s.failed();
        }
        return new Raids.Sum("", done, failed, 0, 0, 0);
    }

    public static final class WynnpathRaidBestFunction extends Base {
        @Override
        String text(Raids.Sum sum) {
            return Raids.time(sum.best());
        }
    }

    public static final class WynnpathRaidAverageFunction extends Base {
        @Override
        String text(Raids.Sum sum) {
            return Raids.time(sum.average());
        }
    }

    public static final class WynnpathRaidCountFunction extends Base {
        @Override
        String text(Raids.Sum sum) {
            return String.valueOf(sum.done());
        }
    }

    public static final class WynnpathRaidFailedFunction extends Base {
        @Override
        String text(Raids.Sum sum) {
            return String.valueOf(sum.failed());
        }
    }

    public static final class WynnpathRaidSessionFunction extends Function<String> {
        @Override
        public String getValue(FunctionArguments arguments) {
            return String.valueOf(Raids.sessionDone());
        }
    }

    public static final class WynnpathRaidRateFunction extends Function<String> {
        @Override
        public String getValue(FunctionArguments arguments) {
            return Raids.sessionRate();
        }
    }
}
