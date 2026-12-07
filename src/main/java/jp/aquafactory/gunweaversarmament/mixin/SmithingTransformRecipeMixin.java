package jp.aquafactory.gunweaversarmament.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import jp.aquafactory.gunweaversarmament.item.spellbook.GunweavingSpellBookItem;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import org.spongepowered.asm.mixin.Mixin;

import static io.redspace.ironsspellbooks.registries.ItemRegistry.DIAMOND_SPELL_BOOK;

@Mixin(SmithingTransformRecipe.class)
public abstract class SmithingTransformRecipeMixin {
    @WrapMethod(method = "assemble(Lnet/minecraft/world/item/crafting/SmithingRecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;")
    private ItemStack gunweaversarmament$preserveManualSpellSlots(SmithingRecipeInput input,
                                                                 HolderLookup.Provider registries,
                                                                 Operation<ItemStack> original) {
        var result = original.call(input, registries);
        var base = input.base();
        if (result.getItem() instanceof GunweavingSpellBookItem && base.is(DIAMOND_SPELL_BOOK.get())) {
            // Iron's が変換先の既定枠で作り直したコンテナを、追加枠を含む素材本のデータに戻す。
            var spells = ISpellContainer.get(base);
            if (spells != null) {
                ISpellContainer.set(result, spells);
            }
        }
        return result;
    }
}
