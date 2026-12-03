package io.github.micaui.neoforge;

import java.util.Objects;
import java.util.function.BiConsumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** A typed server-to-client snapshot for the currently open menu. */
public record ResourceSnapshot<T>(int menuId, T value) {
    public ResourceSnapshot {
        Objects.requireNonNull(value);
    }

    /** Composes the menu scope with a mod's own bounded resource codec. */
    public static <B extends FriendlyByteBuf, T> StreamCodec<B, ResourceSnapshot<T>> codec(
            StreamCodec<? super B, T> valueCodec) {
        return StreamCodec.composite(ByteBufCodecs.VAR_INT, ResourceSnapshot<T>::menuId,
                valueCodec, ResourceSnapshot<T>::value, ResourceSnapshot::new);
    }

    /** Call from a registered clientbound handler on the game thread. */
    public <M extends AbstractContainerMenu> boolean apply(Player player, Class<M> menuType, BiConsumer<M, T> update) {
        var menu = player.containerMenu;
        if (!player.level().isClientSide() || menu.containerId != menuId || !menuType.isInstance(menu)) return false;
        update.accept(menuType.cast(menu), value);
        return true;
    }
}
