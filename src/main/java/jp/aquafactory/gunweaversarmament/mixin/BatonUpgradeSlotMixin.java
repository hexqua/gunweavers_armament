package jp.aquafactory.gunweaversarmament.mixin;

import io.redspace.ironsspellbooks.util.UpgradeUtils;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = UpgradeUtils.class, remap = false)
abstract class BatonUpgradeSlotMixin {
    @Inject(method = "getRelevantEquipmentSlot", at = @At("HEAD"), cancellable = true)
    private static void gunweaversarmament$useOffhandUpgradeSlot(ItemStack stack, CallbackInfoReturnable<String> cir) {
        if (stack.is(ItemRegistry.GUNWEAVERS_BATON.get())) {
            cir.setReturnValue(EquipmentSlot.OFFHAND.getName());
        }
    }
}
