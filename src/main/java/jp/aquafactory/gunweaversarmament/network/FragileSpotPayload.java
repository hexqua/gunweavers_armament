package jp.aquafactory.gunweaversarmament.network;

import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.NotNull;

import java.util.function.BiConsumer;

public record FragileSpotPayload(int targetId, Vec3 offset, long start, long end) implements CustomPacketPayload {
    public static final Type<FragileSpotPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "fragile_spot"));
    public static final StreamCodec<FriendlyByteBuf, FragileSpotPayload> STREAM_CODEC =
            StreamCodec.of(FragileSpotPayload::encode, FragileSpotPayload::decode);
    private static BiConsumer<Player, FragileSpotPayload> clientHandler = (player, spot) -> {};

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, STREAM_CODEC,
                (spot, context) -> clientHandler.accept(context.player(), spot));
    }

    public static void setClientHandler(BiConsumer<Player, FragileSpotPayload> handler) {
        clientHandler = handler;
    }

    @Override
    public @NotNull Type<FragileSpotPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buffer, FragileSpotPayload spot) {
        buffer.writeVarInt(spot.targetId());
        buffer.writeVec3(spot.offset());
        buffer.writeLong(spot.start());
        buffer.writeLong(spot.end());
    }

    private static FragileSpotPayload decode(FriendlyByteBuf buffer) {
        return new FragileSpotPayload(buffer.readVarInt(), buffer.readVec3(), buffer.readLong(), buffer.readLong());
    }
}
