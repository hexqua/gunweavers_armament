package jp.aquafactory.gunweaversarmament.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.network.FragileSpotPayload;
import jp.aquafactory.gunweaversarmament.spell.attachfragile.FragileSpot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = GunweaversArmament.MODID, value = Dist.CLIENT)
public final class FragileSpotRenderer {
    private static final Map<LivingEntity, FragileSpotPayload> SPOTS = new WeakHashMap<>();
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            GunweaversArmament.MODID, "textures/spell/attach_fragile_spot.png");
    private static final RenderType TYPE = RenderType.create("gunweaversarmament_fragile_spot",
            DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 1536,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getPositionTexColorShader))
                    .setTextureState(new RenderStateShard.TextureStateShard(TEXTURE, false, false))
                    .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL).createCompositeState(false));

    private FragileSpotRenderer() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> FragileSpotPayload.setClientHandler((player, spot) -> {
            if (player.level().getEntity(spot.targetId()) instanceof LivingEntity target) {
                SPOTS.put(target, spot);
            }
        }));
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        SPOTS.clear();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || SPOTS.isEmpty()) {
            return;
        }
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        long now = minecraft.level.getGameTime();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = minecraft.renderBuffers().bufferSource();
        var camera = event.getCamera();
        var pose = event.getPoseStack();
        var iterator = SPOTS.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            var target = entry.getKey();
            var spot = entry.getValue();
            if (target.level() != minecraft.level || !target.isAlive() || now >= spot.end()) {
                iterator.remove();
                continue;
            }
            if (target.isInvisibleTo(minecraft.player) || !event.getFrustum().isVisible(target.getBoundingBox().inflate(1))) {
                continue;
            }
            float yaw = Mth.rotLerp(partial, target.yBodyRotO, target.yBodyRot);
            var relative = FragileSpot.position(spot.offset(), target.getPosition(partial), target.getBbHeight(), yaw)
                    .subtract(camera.getPosition());
            var center = relative.subtract(relative.normalize().scale(0.075));
            pose.pushPose();
            pose.translate(center.x, center.y, center.z);
            pose.mulPose(camera.rotation());
            draw(buffers.getBuffer(TYPE), pose.last().pose(), now - spot.start() + partial, spot.end() - now - partial);
            pose.popPose();
        }
        buffers.endBatch(TYPE);
    }

    private static void draw(VertexConsumer vertices, Matrix4f pose, float age, float remaining) {
        float appear = smooth(age / 6);
        float fade = smooth(remaining / 10);
        float alpha = 0.66F * appear * fade;
        float half = 0.375F * (1 + 0.15F * (1 - appear) + 0.10F * (1 - fade));
        int tint = 0xFFB6AF;
        layer(vertices, pose, half, tint, alpha);

        // 付与・解除のフェードは共通。拡大する残光だけを5tickで黒へ減衰させる。
        float phase = Math.max(0, age) % 5 / 5;
        int glow = FastColor.ARGB32.lerp(0.55F * (1 - phase), 0, tint);
        layer(vertices, pose, half * (1 + 0.2F * phase), glow, alpha);
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static void layer(VertexConsumer vertices, Matrix4f pose, float r, int rgb, float alpha) {
        int color = rgb | (Math.round(alpha * 255) << 24);
        // 16px の画像内で照準の中心は (7.5, 7.5)。
        float min = -r * 15 / 16;
        float max = r * 17 / 16;
        vertices.addVertex(pose, min, -max, 0).setUv(0, 1).setColor(color);
        vertices.addVertex(pose, max, -max, 0).setUv(1, 1).setColor(color);
        vertices.addVertex(pose, max, -min, 0).setUv(1, 0).setColor(color);
        vertices.addVertex(pose, min, -min, 0).setUv(0, 0).setColor(color);
    }
}
