package jp.aquafactory.gunweaversarmament.mixin.compat;

import io.redspace.irons_artifice.menu.GunContainer;
import jp.aquafactory.artificesassorite.config.ModifierValues;
import jp.aquafactory.artificesassorite.item.modifier.enchantedmagazine.EnchantedMagazine;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

// todo: Assortie が予備弾の消費 API を配布したら、その API に置き換えてこの Mixin を削除する.
@Mixin(value = EnchantedMagazine.class, remap = false)
public interface EnchantedMagazineInvoker {
    @Invoker("effectiveSlots")
    static List<Integer> gunweaversarmament$effectiveSlots(
            GunContainer slots, int capacity, ModifierValues.EnchantedMagazine settings) {
        throw new AssertionError();
    }

    @Invoker("setStored")
    static void gunweaversarmament$setStored(ItemStack modifier, int rounds) {
        throw new AssertionError();
    }

    @Invoker("save")
    static void gunweaversarmament$save(LivingEntity shooter, GunContainer slots) {
        throw new AssertionError();
    }
}
