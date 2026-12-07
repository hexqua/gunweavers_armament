package jp.aquafactory.gunweaversarmament.client.spellbook;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.item.spellbook.GunweavingSpellBookItem;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public final class GunweavingSpellBookRenderer extends GeoItemRenderer<GunweavingSpellBookItem> {
    public static final GeoRenderProvider PROVIDER = new GeoRenderProvider() {
        private GunweavingSpellBookRenderer renderer;

        @Override
        public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
            if (renderer == null) {
                renderer = new GunweavingSpellBookRenderer();
            }
            return renderer;
        }
    };

    private GunweavingSpellBookRenderer() {
        super(new SpellBookModel());
    }

    @Override
    public long getInstanceId(GunweavingSpellBookItem item) {
        // 同じフレームでも、別の本や開閉状態に切り替わったときは共有ボーンにポーズを適用し直す。
        return 2L * BuiltInRegistries.ITEM.getId(item) + (renderPerspective == ItemDisplayContext.HEAD ? 1 : 0);
    }

    @Override
    public void renderRecursively(PoseStack poseStack, GunweavingSpellBookItem item, GeoBone bone,
                                  RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                                  boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        if (renderPerspective == ItemDisplayContext.FIXED || !bone.getName().equals("holster")) {
            super.renderRecursively(poseStack, item, bone, renderType, bufferSource, buffer, isReRender,
                    partialTick, packedLight, packedOverlay, colour);
        }
    }

    private static final class SpellBookModel extends GeoModel<GunweavingSpellBookItem> {
        private static final ResourceLocation GEOMETRY = ResourceLocation.fromNamespaceAndPath(
                GunweaversArmament.MODID, "geo/gunweaving_spellbook_base.geo.json");
        private static final ResourceLocation ANIMATIONS = ResourceLocation.fromNamespaceAndPath(
                GunweaversArmament.MODID, "animations/gunweaving_spellbook_base.animation.json");

        @Override
        public ResourceLocation getModelResource(GunweavingSpellBookItem item) {
            return GEOMETRY;
        }

        @Override
        public ResourceLocation getTextureResource(GunweavingSpellBookItem item) {
            return BuiltInRegistries.ITEM.getKey(item).withPath(path -> "textures/geo/" + path + ".png");
        }

        @Override
        public ResourceLocation getAnimationResource(GunweavingSpellBookItem item) {
            return ANIMATIONS;
        }
    }
}
