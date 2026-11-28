package jp.aquafactory.gunweaversarmament.network;

import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.NotNull;

import java.util.function.BiConsumer;

public record GunBurstPayload(long gunId, int slot, boolean active) implements CustomPacketPayload {
    public static final Type<GunBurstPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "gun_burst"));
    public static final StreamCodec<FriendlyByteBuf, GunBurstPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, GunBurstPayload::gunId,
            ByteBufCodecs.VAR_INT, GunBurstPayload::slot,
            ByteBufCodecs.BOOL, GunBurstPayload::active,
            GunBurstPayload::new);
    private static BiConsumer<Player, GunBurstPayload> clientHandler = (player, burst) -> {};

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, STREAM_CODEC,
                (burst, context) -> clientHandler.accept(context.player(), burst));
    }

    public static void setClientHandler(BiConsumer<Player, GunBurstPayload> handler) {
        clientHandler = handler;
    }

    @Override
    public @NotNull Type<GunBurstPayload> type() {
        return TYPE;
    }
}
