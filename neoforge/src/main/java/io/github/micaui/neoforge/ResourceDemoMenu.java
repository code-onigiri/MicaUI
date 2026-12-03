package io.github.micaui.neoforge;

import io.github.micaui.core.ResourceAmount;
import io.github.micaui.core.SteamReading;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import io.github.micaui.core.ResourceMonitorUi;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Local example with server-owned NeoForge handles and read-only client bindings. */
final class ResourceDemoMenu extends AbstractContainerMenu {
    private static final int WATER = 0;
    private static final int WATER_CAPACITY = 1;
    private static final int ENERGY = 2;
    private static final int ENERGY_CAPACITY = 3;

    private final Player owner;
    private final SimpleContainerData readings = new SimpleContainerData(4);
    private final ServerSample sample;
    private long nextUpdate;
    private SteamReading steam = new SteamReading(0, 0);
    private SteamReading sentSteam;

    ResourceDemoMenu(int id, Inventory inventory) {
        super(MicaUiMod.RESOURCES.get(), id);
        owner = inventory.player;
        if (owner.level().isClientSide()) {
            sample = null;
        } else {
            sample = new ServerSample();
            steam = new SteamReading(4_500_000_000L, 450);
            nextUpdate = owner.level().getGameTime() + 20;
            refreshReadings();
        }
        addDataSlots(readings);
    }

    @Override
    public void broadcastChanges() {
        long now = owner.level().getGameTime();
        if (sample != null && now >= nextUpdate) {
            sample.water.drain(125, FluidAction.EXECUTE);
            sample.energy.extractEnergy(1_000, false);
            refreshReadings();
            steam = new SteamReading(Math.max(0, steam.amount() - 25_000_000), Math.max(0, steam.temperature() - 1));
            nextUpdate = now + 20;
        }
        super.broadcastChanges();
        if (owner instanceof ServerPlayer player && player.containerMenu == this && stillValid(player) && !steam.equals(sentSteam)) {
            PacketDistributor.sendToPlayer(player, new SteamReadingPayload(new ResourceSnapshot<>(containerId, steam)));
            sentSteam = steam;
        }
    }

    private void refreshReadings() {
        readings.set(WATER, sample.water.getFluidInTank(0).getAmount());
        readings.set(WATER_CAPACITY, sample.water.getTankCapacity(0));
        readings.set(ENERGY, sample.energy.getEnergyStored());
        readings.set(ENERGY_CAPACITY, sample.energy.getMaxEnergyStored());
    }

    SteamReading steam() { return steam; }

    void acceptSteam(SteamReading value) { steam = value; }

    ResourceAmount water() {
        return new ResourceAmount(readings.get(WATER), readings.get(WATER_CAPACITY), "mB",
                ResourceMonitorUi.WATER_COLOR);
    }

    ResourceAmount energy() {
        return new ResourceAmount(readings.get(ENERGY), readings.get(ENERGY_CAPACITY), "FE",
                ResourceMonitorUi.ENERGY_COLOR);
    }

    @Override
    public boolean stillValid(Player player) {
        return player == owner && player.isAlive();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    private static final class ServerSample {
        final FluidTank water = new FluidTank(8_000);
        final EnergyStorage energy = new EnergyStorage(100_000, 100_000, 100_000, 80_000);

        ServerSample() {
            water.fill(new FluidStack(Fluids.WATER, 6_000), FluidAction.EXECUTE);
        }
    }
}
