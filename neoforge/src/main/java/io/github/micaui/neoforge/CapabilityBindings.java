package io.github.micaui.neoforge;

import io.github.micaui.core.Binding;
import io.github.micaui.core.ResourceAmount;
import java.util.Objects;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Read-only display adapters. Screens should bind to a client-side synchronized view. */
public final class CapabilityBindings {
    private CapabilityBindings() {}

    public static Binding<ResourceAmount> energy(IEnergyStorage storage, int color) {
        Objects.requireNonNull(storage);
        return () -> new ResourceAmount(storage.getEnergyStored(), storage.getMaxEnergyStored(), "FE", color);
    }

    public static Binding<ResourceAmount> fluid(IFluidHandler storage, int tank, int color) {
        Objects.requireNonNull(storage);
        if (tank < 0 || tank >= storage.getTanks()) {
            throw new IllegalArgumentException("Invalid tank index: " + tank);
        }
        return () -> {
            if (tank >= storage.getTanks()) {
                return new ResourceAmount(0, 0, "mB", color);
            }
            return new ResourceAmount(storage.getFluidInTank(tank).getAmount(), storage.getTankCapacity(tank), "mB", color);
        };
    }
}
