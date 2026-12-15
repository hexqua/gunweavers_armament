package jp.aquafactory.gunweaversarmament.compat;

import com.ironsspellbullet.event.ActiveSpellBulletManager;
import io.redspace.irons_artifice.item.GunItem;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

public final class SpellbulletHudAmmo {
    private SpellbulletHudAmmo() {
    }

    public static boolean canIncludeManual(Player player) {
        var gun = player.getMainHandItem();
        return ModList.get().isLoaded("irons_spell_bullet")
                && gun.getItem() instanceof GunItem && player.isAlive() && !player.isSpectator()
                && !player.hasInfiniteMaterials() && Loaded.isNormalSelected(player)
                && HeavyArtilleryReloadCost.usesOneRoundPerSlot(player, gun);
    }

    private static final class Loaded {
        private static boolean isNormalSelected(Player player) {
            return ActiveSpellBulletManager.NORMAL_BULLET.equals(ActiveSpellBulletManager.getSelectedSpell(player.getUUID()));
        }
    }
}
