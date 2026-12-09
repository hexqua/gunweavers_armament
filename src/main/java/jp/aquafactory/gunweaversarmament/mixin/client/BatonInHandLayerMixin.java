package jp.aquafactory.gunweaversarmament.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.redspace.irons_artifice.data.HandOccupancy;
import io.redspace.irons_artifice.item.GunItem;
import jp.aquafactory.gunweaversarmament.client.baton.GunweaversBatonRenderer;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerItemInHandLayer.class)
abstract class BatonInHandLayerMixin {
    @Unique
    private static final double GUNWEAVERSARMAMENT_MODEL_PIXEL = 1.0 / 16.0;

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void gunweaversarmament$drawBatonAtHip(LivingEntity player, ItemStack stack, ItemDisplayContext context,
                                                  HumanoidArm arm, PoseStack pose, MultiBufferSource buffers,
                                                  int light, CallbackInfo ci) {
        if (arm == player.getMainArm() || !stack.is(ItemRegistry.GUNWEAVERS_BATON.get())
                || !(player.getMainHandItem().getItem() instanceof GunItem gun)
                || gun.getGun().defaultOccupancy() != HandOccupancy.BOTH) {
            return;
        }

        var model = (HumanoidModel<?>) ((RenderLayer<?, ?>) (Object) this).getParentModel();
        double hipX = player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? 5 : 6;
        pose.pushPose();
        try {
            model.body.translateAndRotate(pose);
            pose.translate(hipX * GUNWEAVERSARMAMENT_MODEL_PIXEL, 9 * GUNWEAVERSARMAMENT_MODEL_PIXEL, 0);
            pose.scale(0.75f, 0.75f, 0.75f);
            pose.translate(-0.5, -0.51, -0.5);
            GunweaversBatonRenderer.PROVIDER.getGeoItemRenderer()
                    .renderByItem(stack, ItemDisplayContext.FIXED, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        } finally {
            pose.popPose();
        }
        ci.cancel();
    }
}
