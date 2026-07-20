package org.destroyermob.beyondfood.food;

public enum ProfileSource {
    FALLBACK("fallback"),
    RECIPE("recipe"),
    TAG_OVERRIDE("tag_override"),
    EXACT_OVERRIDE("exact_override");

    private final String serializedName;

    ProfileSource(String serializedName) {
        this.serializedName = serializedName;
    }

    public String serializedName() {
        return serializedName;
    }

    public String translationKey() {
        return "source.beyondfood." + serializedName;
    }
}
