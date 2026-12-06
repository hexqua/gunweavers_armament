package jp.aquafactory.gunweaversarmament.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.redspace.irons_artifice.item.TricorneItem;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TricorneItem.class, remap = false)
abstract class TricorneItemMixin {
    // 弾倉容量の補正を含め、判定後の処理は Artifice と互換 MOD に任せる。
    @WrapOperation(method = {"handleTricorneAbility", "attributeTooltip"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/core/Holder;)Z"))
    private static boolean gunweaversarmament$acceptSpellMarshalHat(ItemStack stack, Holder<Item> originalHat,
                                                                    Operation<Boolean> original) {
        return original.call(stack, originalHat) || stack.is(ItemRegistry.SPELL_MARSHAL_TRICORNE_HAT);
    }
}
