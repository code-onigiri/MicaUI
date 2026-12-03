package io.github.micaui.neoforge;

import io.github.micaui.core.SteamReading;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

record SteamReadingPayload(ResourceSnapshot<SteamReading> snapshot) implements CustomPacketPayload {
    private static final Type<SteamReadingPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MicaUiMod.ID, "steam_reading"));
    private static final StreamCodec<RegistryFriendlyByteBuf, SteamReading> VALUE_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, SteamReading::amount,
            ByteBufCodecs.VAR_INT, SteamReading::temperature, SteamReading::new);
    private static final StreamCodec<RegistryFriendlyByteBuf, SteamReadingPayload> CODEC =
            ResourceSnapshot.<RegistryFriendlyByteBuf, SteamReading>codec(VALUE_CODEC)
                    .map(SteamReadingPayload::new, SteamReadingPayload::snapshot);

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC,
                (payload, context) -> payload.snapshot.apply(context.player(), ResourceDemoMenu.class, ResourceDemoMenu::acceptSteam));
    }

    @Override
    public Type<SteamReadingPayload> type() { return TYPE; }
}
