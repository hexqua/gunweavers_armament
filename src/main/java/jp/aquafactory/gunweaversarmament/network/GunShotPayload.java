package jp.aquafactory.gunweaversarmament.network;

import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec2;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.function.BiConsumer;

public record GunShotPayload(long gunId, int slot, int duration, float cuePitch,
                             Vec2 permanentRecoil, Vec2 cameraRecoil) implements CustomPacketPayload {
    public static final Type<GunShotPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "gun_shot"));
    public static final StreamCodec<FriendlyByteBuf, GunShotPayload> STREAM_CODEC =
            StreamCodec.of(GunShotPayload::encode, GunShotPayload::decode);
    private static BiConsumer<Player, GunShotPayload> clientHandler = (player, shot) -> {};

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, STREAM_CODEC,
                (shot, context) -> clientHandler.accept(context.player(), shot));
    }

    public static void setClientHandler(BiConsumer<Player, GunShotPayload> handler) {
        clientHandler = handler;
    }

    @Override
    public Type<GunShotPayload> type() {
        return TYPE;
    }

    private static void encode(FriendlyByteBuf buffer, GunShotPayload shot) {
        buffer.writeLong(shot.gunId());
        buffer.writeVarInt(shot.slot());
        buffer.writeVarInt(shot.duration());
        buffer.writeFloat(shot.cuePitch());
        buffer.writeFloat(shot.permanentRecoil().x);
        buffer.writeFloat(shot.permanentRecoil().y);
        buffer.writeFloat(shot.cameraRecoil().x);
        buffer.writeFloat(shot.cameraRecoil().y);
    }

    private static GunShotPayload decode(FriendlyByteBuf buffer) {
        return new GunShotPayload(buffer.readLong(), buffer.readVarInt(), buffer.readVarInt(), buffer.readFloat(),
                new Vec2(buffer.readFloat(), buffer.readFloat()), new Vec2(buffer.readFloat(), buffer.readFloat()));
    }
}
