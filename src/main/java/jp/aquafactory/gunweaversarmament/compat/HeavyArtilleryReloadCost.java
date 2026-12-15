package jp.aquafactory.gunweaversarmament.compat;

import com.heavyartillery.weapon.trait.ReserveAmmo;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

public final class HeavyArtilleryReloadCost {
    private HeavyArtilleryReloadCost() {
    }

    public static boolean usesOneRoundPerSlot(Player player, ItemStack gun) {
        var mods = ModList.get();
        return !mods.isLoaded("irons_spell_bullet") || !mods.isLoaded("artifice_heavy_artillery")
                || Loaded.usesOneRoundPerSlot(player, gun);
    }

    private static final class Loaded {
        private static boolean usesOneRoundPerSlot(Player player, ItemStack gun) {
            return ReserveAmmo.cost(player, gun) == 1.0;
        }
    }
}
