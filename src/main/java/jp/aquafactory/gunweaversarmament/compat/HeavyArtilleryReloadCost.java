package jp.aquafactory.gunweaversarmament.compat;

import com.heavyartillery.weapon.trait.ReloadFinish;
import com.heavyartillery.weapon.trait.ReserveAmmo;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.util.function.IntConsumer;

public final class HeavyArtilleryReloadCost {
    private HeavyArtilleryReloadCost() {
    }

    public static boolean paySpellbulletReload(Player player, ItemStack gun, int slots, IntConsumer consume) {
        return ModList.get().isLoaded("artifice_heavy_artillery") && Loaded.pay(player, gun, slots, consume);
    }

    private static final class Loaded {
        private static boolean pay(Player player, ItemStack gun, int slots, IntConsumer consume) {
            if (ReloadFinish.gun() != gun || ReserveAmmo.cost(player, gun) == 1.0) {
                return false;
            }

            // 内側の Spellbullet 処理では通常弾を取り出すだけなので、再換算を抑止する。
            ReserveAmmo.pay(player, gun, slots, paid -> ReloadFinish.run(null, () -> {
                consume.accept(paid);
                return null;
            }));
            return true;
        }
    }
}
