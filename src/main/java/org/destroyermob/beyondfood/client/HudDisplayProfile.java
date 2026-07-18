package org.destroyermob.beyondfood.client;

public enum HudDisplayProfile {
    DETAILED("Detailed"),
    COMPACT("Compact"),
    MINIMAL("Minimal"),
    HIDDEN("Hidden");

    private final String displayName;

    HudDisplayProfile(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public HudDisplayProfile next() {
        HudDisplayProfile[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
