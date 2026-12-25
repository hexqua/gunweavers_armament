package jp.aquafactory.gunweaversarmament.spell.tripleburst;

import io.redspace.irons_artifice.api.GunAboutToShootEvent;
import io.redspace.irons_artifice.item.FireDelayState;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.PendingShot;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.network.GunBurstPayload;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShot;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShotEffect;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShotOptions.FireDelay;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShotOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import software.bernie.geckolib.animatable.GeoItem;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@EventBusSubscriber(modid = GunweaversArmament.MODID)
final class TripleBurstSequence {
    private static final int SHOT_INTERVAL = 3;
    private static final Map<ServerPlayer, Burst> ACTIVE = new HashMap<>();

    private TripleBurstSequence() {
    }

    static boolean isActive(ServerPlayer player) {
        return ACTIVE.containsKey(player);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void blockOrdinaryFire(GunAboutToShootEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !GunweavingShot.isSpellShot(player, event.getShotProfile())) {
            var burst = ACTIVE.get(player);
            if (burst != null && burst.gun == event.getShotProfile().itemStack() && burst.isStillHeld(player)) {
                event.setCanceled(true);
            }
        }
    }

    static void start(ServerPlayer player, Level level, ItemStack gun, int slot, float damage, float recoil) {
        long gunId = GeoItem.getId(gun);
        var burst = new Burst(level, gun, gunId, slot, level.getGameTime() + SHOT_INTERVAL, 2, damage, recoil);
        if (burst.canContinue(player) && ACTIVE.putIfAbsent(player, burst) == null) {
            PendingShot.clear(player);
            PacketDistributor.sendToPlayer(player, new GunBurstPayload(gunId, slot, true));
        }
    }

    @SubscribeEvent
    static void tick(LevelTickEvent.Pre event) {
        if (ACTIVE.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        for (ServerPlayer player : List.copyOf(ACTIVE.keySet())) {
            var burst = ACTIVE.get(player);
            if (burst != null && burst.level == level) {
                advance(player, burst, level.getGameTime());
            }
        }
    }

    private static void advance(ServerPlayer player, Burst burst, long now) {
        // Artifice の先行入力は銃 ID を持たない。バースト中の銃の待機分だけを破棄する。
        if (FireDelayState.get(player).gunId() == burst.gunId) {
            PendingShot.clear(player);
        }

        if (!burst.canContinue(player) || now > burst.nextShot) {
            finish(player);
        } else if (now == burst.nextShot) {
            boolean fired = GunweavingShot.fire(player, GunweavingShotOptions.standard(FireDelay.IGNORE)
                    .free().withDamageAndRecoil(burst.damage, burst.recoil), GunweavingShotEffect.NONE).fired();
            if (!fired || burst.shotsLeft == 1 || !burst.canContinue(player)) {
                finish(player);
            } else {
                ACTIVE.replace(player, burst, new Burst(burst.level, burst.gun, burst.gunId, burst.slot,
                        burst.nextShot + SHOT_INTERVAL, burst.shotsLeft - 1, burst.damage, burst.recoil));
            }
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            finish(player);
        }
    }

    @SubscribeEvent
    static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            finish(player);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ACTIVE.remove(player);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
    }

    private static void finish(ServerPlayer player) {
        var burst = ACTIVE.remove(player);
        if (burst != null) {
            if (FireDelayState.get(player).gunId() == burst.gunId) {
                PendingShot.clear(player);
            }
            PacketDistributor.sendToPlayer(player, new GunBurstPayload(burst.gunId, burst.slot, false));
        }
    }

    private record Burst(Level level, ItemStack gun, long gunId, int slot, long nextShot, int shotsLeft,
                         float damage, float recoil) {
        boolean isStillHeld(ServerPlayer player) {
            return player.level() == level && player.getInventory().selected == slot && player.getMainHandItem() == gun;
        }

        boolean canContinue(ServerPlayer player) {
            return player.isAlive() && !player.isRemoved() && !player.isSpectator()
                    && isStillHeld(player) && !GunItem.isReloading(gun);
        }
    }
}
