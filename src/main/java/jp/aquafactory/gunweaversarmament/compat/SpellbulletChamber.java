package jp.aquafactory.gunweaversarmament.compat;

import com.ironsspellbullet.component.ModDataComponents;
import com.ironsspellbullet.component.SpellChamberData;
import io.redspace.irons_artifice.item.GunItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

public final class SpellbulletChamber {
    private SpellbulletChamber() {
    }

    public static boolean hasSpecialAmmo(ItemStack stack) {
        return stack.getItem() instanceof GunItem && ModList.get().isLoaded("irons_spell_bullet")
                && Loaded.hasSpecialAmmo(stack);
    }

    private static final class Loaded {
        private static boolean hasSpecialAmmo(ItemStack gun) {
            var chamber = gun.getOrDefault(ModDataComponents.LOADED_SPELLS.get(), SpellChamberData.EMPTY);
            return chamber.loadedSpells().stream().anyMatch(SpellChamberData.SpellSlotEntry::hasSpell);
        }
    }
}
