package jp.aquafactory.gunweaversarmament.compat;

import jp.aquafactory.artificesassorite.api.ReserveAmmoApi;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

public final class AssortieReserveAmmo {
    private static final String MOD_ID = "artificesassortie";

    private AssortieReserveAmmo() {
    }

    public static long count(Player player, ItemStack gun) {
        return ModList.get().isLoaded(MOD_ID) ? Loaded.count(player, gun) : 0;
    }

    public static void consume(ServerPlayer player, ItemStack gun, long rounds) {
        if (ModList.get().isLoaded(MOD_ID)) {
            Loaded.consume(player, gun, rounds);
        }
    }

    private static final class Loaded {
        private static long count(Player player, ItemStack gun) {
            return ReserveAmmoApi.count(player, gun);
        }

        private static void consume(ServerPlayer player, ItemStack gun, long rounds) {
            ReserveAmmoApi.consume(player, gun, rounds, ReserveAmmoApi.ConsumptionOrder.BACK_TO_FRONT);
        }
    }
}
