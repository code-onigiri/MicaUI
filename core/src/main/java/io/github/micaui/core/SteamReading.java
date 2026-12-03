package io.github.micaui.core;

/** Example of a mod-specific resource model with a quantity and temperature. */
public record SteamReading(long amount, int temperature) {
    public SteamReading {
        if (amount < 0 || temperature < 0) throw new IllegalArgumentException("Negative steam reading");
    }

    public ResourceAmount display() {
        return new ResourceAmount(amount, 5_000_000_000L, "units", 0xff757a86);
    }
}
