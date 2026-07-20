package org.destroyermob.beyondfood.client;

public enum HudDisplayProfile {
    DETAILED,
    COMPACT,
    MINIMAL,
    HIDDEN;

    public String translationKey() {
        return "screen.beyondfood.hud.profile." + name().toLowerCase(java.util.Locale.ROOT);
    }

    public HudDisplayProfile next() {
        HudDisplayProfile[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
