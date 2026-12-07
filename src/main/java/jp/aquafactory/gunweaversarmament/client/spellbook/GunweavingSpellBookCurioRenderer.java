package jp.aquafactory.gunweaversarmament.client.spellbook;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

final class GunweavingSpellBookCurioRenderer implements ICurioRenderer {
    private static final double MODEL_PIXEL = 1.0 / 16.0;

    @Override
    public <T extends LivingEntity, M extends EntityModel<T>> void render(
            ItemStack stack, SlotContext slot, PoseStack poseStack, RenderLayerParent<T, M> parent,
            MultiBufferSource buffers, int light, float limbSwing, float limbSwingAmount, float partialTicks,
            float ageInTicks, float netHeadYaw, float headPitch) {
        if (!(parent.getModel() instanceof HumanoidModel<?> humanoid)) {
            return;
        }

        LivingEntity wearer = slot.entity();
        double hipX = wearer != null && !wearer.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? -5.5 : -4.5;
        poseStack.pushPose();
        try {
            humanoid.body.translateAndRotate(poseStack);
            poseStack.translate(hipX * MODEL_PIXEL, 9 * MODEL_PIXEL, 0);
            poseStack.mulPose(Axis.ZP.rotationDegrees(185));
            poseStack.scale(0.625f, 0.625f, 0.625f);
            poseStack.translate(0, -12 * MODEL_PIXEL, 0);

            // ItemRenderer を経由しないので、カスタム描画の原点補正をここで行う。
            poseStack.translate(-0.5, -0.5, -0.5);
            var renderer = GunweavingSpellBookRenderer.PROVIDER.getGeoItemRenderer();
            if (renderer != null) {
                renderer.renderByItem(stack, ItemDisplayContext.FIXED, poseStack, buffers, light, OverlayTexture.NO_OVERLAY);
            }
        } finally {
            poseStack.popPose();
        }
    }
}
