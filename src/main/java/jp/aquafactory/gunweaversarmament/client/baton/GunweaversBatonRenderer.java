package jp.aquafactory.gunweaversarmament.client.baton;

import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.item.GunweaversBatonItem;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public final class GunweaversBatonRenderer extends GeoItemRenderer<GunweaversBatonItem> {
    public static final GeoRenderProvider PROVIDER = new GeoRenderProvider() {
        private GunweaversBatonRenderer renderer;

        @Override
        public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
            if (renderer == null) {
                renderer = new GunweaversBatonRenderer();
            }
            return renderer;
        }
    };

    private GunweaversBatonRenderer() {
        super(new BatonModel());
    }

    private static final class BatonModel extends GeoModel<GunweaversBatonItem> {
        private static final ResourceLocation GEOMETRY = ResourceLocation.fromNamespaceAndPath(
                GunweaversArmament.MODID, "geo/gunweavers_baton.geo.json");
        private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
                GunweaversArmament.MODID, "textures/geo/gunweavers_baton.png");
        private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(
                GunweaversArmament.MODID, "animations/gunweavers_baton.animation.json");

        @Override
        public ResourceLocation getModelResource(GunweaversBatonItem item) {
            return GEOMETRY;
        }

        @Override
        public ResourceLocation getTextureResource(GunweaversBatonItem item) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(GunweaversBatonItem item) {
            return ANIMATION;
        }
    }
}
