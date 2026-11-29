package jp.aquafactory.gunweaversarmament.compat;

import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.menu.GunContainer;
import jp.aquafactory.artificesassorite.config.ServerConfig;
import jp.aquafactory.artificesassorite.item.modifier.enchantedmagazine.EnchantedMagazine;
import jp.aquafactory.gunweaversarmament.mixin.compat.EnchantedMagazineInvoker;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

public final class AssortieReserveAmmo {
    public static final String MOD_ID = "artificesassortie";
    // todo: 公開API作ったらバージョン指定無しで普通に動かせるようにする.
    public static final String SUPPORTED_VERSION = "0.3.0";

    private AssortieReserveAmmo() {
    }

    public static long count(Player player, ItemStack gun) {
        return isAvailable() ? Loaded.count(player, gun) : 0;
    }

    public static void consume(ServerPlayer player, ItemStack gun, long rounds) {
        if (isAvailable() && gun.getItem() instanceof GunItem gunItem) {
            Loaded.consume(player, gun, gunItem.magazineCapacity(), rounds);
        }
    }

    private static boolean isAvailable() {
        return ModList.get().getModContainerById(MOD_ID)
                .filter(mod -> SUPPORTED_VERSION.equals(mod.getModInfo().getVersion().toString()))
                .isPresent();
    }

    private static final class Loaded {
        private static long count(Player player, ItemStack gun) {
            return EnchantedMagazine.reserveDisplay(player, gun).rounds();
        }

        private static void consume(ServerPlayer player, ItemStack gun, int capacity, long rounds) {
            var slots = new GunContainer(gun);
            var effective = EnchantedMagazineInvoker.gunweaversarmament$effectiveSlots(
                    slots, capacity, ServerConfig.serverValues().enchantedMagazine());
            long pending = rounds;
            for (int slot : effective.reversed()) {
                ItemStack modifier = slots.getItem(slot);
                int stored = EnchantedMagazine.stored(modifier);
                int consumed = (int) Math.min(pending, stored);
                if (consumed > 0) {
                    EnchantedMagazineInvoker.gunweaversarmament$setStored(modifier, stored - consumed);
                    pending -= consumed;
                }
                if (pending == 0) {
                    break;
                }
            }
            if (pending < rounds) {
                EnchantedMagazineInvoker.gunweaversarmament$save(player, slots);
            }
        }
    }
}
