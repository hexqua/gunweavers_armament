package jp.aquafactory.gunweaversarmament.client;

import io.redspace.irons_artifice.api.GunAboutToShootEvent;
import io.redspace.irons_artifice.item.FireDelayState;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.mixin.client.RecoilManagerAccessor;
import jp.aquafactory.gunweaversarmament.network.GunBurstPayload;
import jp.aquafactory.gunweaversarmament.network.GunShotPayload;
import jp.aquafactory.gunweaversarmament.spell.AbstractGunweavingSpell;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import software.bernie.geckolib.animatable.GeoItem;

@EventBusSubscriber(modid = GunweaversArmament.MODID, value = Dist.CLIENT)
public final class GunShotClient {
    private static Burst burst;

    private GunShotClient() {
    }

    @SubscribeEvent
    public static void registerHandler(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            GunShotPayload.setClientHandler(GunShotClient::apply);
            GunBurstPayload.setClientHandler(GunShotClient::setBurst);
        });
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void preventPredictedShotWhileCasting(GunAboutToShootEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        if (burst != null && burst.matches(player, event.getShotProfile().itemStack())) {
            event.setCanceled(true);
            return;
        }
        if (ClientMagicData.isCasting()
                && SpellRegistry.getSpell(ClientMagicData.getCastingSpellId()) instanceof AbstractGunweavingSpell spell
                && spell.blocksOrdinaryFire()) {
            event.setCanceled(true);
            GunweavingShot.notifyBlockedShot(player, spell);
        }
    }

    public static boolean blocksContinuousFireInput() {
        return ClientMagicData.isCasting()
                && SpellRegistry.getSpell(ClientMagicData.getCastingSpellId()) instanceof AbstractGunweavingSpell spell
                && spell.controlsContinuousFire();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        burst = null;
    }

    private static void setBurst(Player caster, GunBurstPayload state) {
        if (caster instanceof LocalPlayer player) {
            var startingGun = player.getInventory().selected == state.slot()
                    ? player.getMainHandItem() : ItemStack.EMPTY;
            burst = state.active() ? new Burst(player, player.level(), state.gunId(), state.slot(), startingGun) : null;
        }
    }

    private static void apply(Player caster, GunShotPayload shot) {
        if (!(caster instanceof LocalPlayer player) || shot.duration() <= 0) {
            return;
        }
        player.setXRot(player.getXRot() - shot.permanentRecoil().x);
        player.setYRot(player.getYRot() + shot.permanentRecoil().y);
        RecoilManagerAccessor.setPitch(RecoilManagerAccessor.getPitch() + shot.cameraRecoil().x);
        RecoilManagerAccessor.setYaw(RecoilManagerAccessor.getYaw() + shot.cameraRecoil().y);

        var held = player.getMainHandItem();
        long clientGunId = GeoItem.getId(held);
        if (player.getInventory().selected == shot.slot() && held.getItem() instanceof GunItem
                && (clientGunId == shot.gunId() || clientGunId == Long.MAX_VALUE)) {
            FireDelayState.start(player, held, shot.duration(), shot.cuePitch());
        }
    }

    private record Burst(LocalPlayer player, Level level, long gunId, int slot, ItemStack startingGun) {
        boolean matches(LocalPlayer shooter, ItemStack gun) {
            long clientGunId = GeoItem.getId(gun);
            return player == shooter && level == shooter.level() && shooter.getInventory().selected == slot
                    && gun == shooter.getMainHandItem()
                    && (clientGunId == gunId || (clientGunId == Long.MAX_VALUE && gun == startingGun));
        }
    }
}
