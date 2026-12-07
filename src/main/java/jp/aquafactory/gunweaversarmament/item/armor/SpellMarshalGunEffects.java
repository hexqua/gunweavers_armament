package jp.aquafactory.gunweaversarmament.item.armor;

import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.GunItem;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import software.bernie.geckolib.animatable.GeoItem;

import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = GunweaversArmament.MODID)
public final class SpellMarshalGunEffects {
    public static final int DRAW_WINDOW_TICKS = 20;
    public static final double SNEAK_BLOWBACK_MULTIPLIER = 0.25;

    private static final Map<Player, HeldGun> SERVER_GUNS = new WeakHashMap<>();
    private static final Map<Player, HeldGun> CLIENT_GUNS = new WeakHashMap<>();

    private SpellMarshalGunEffects() {
    }

    @SubscribeEvent
    public static void trackHeldGun(PlayerTickEvent.Pre event) {
        trackHeldGun(event.getEntity());
    }

    public static void trackHeldGun(Entity shooter) {
        if (shooter instanceof Player player) {
            updateHeldGun(player);
        }
    }

    public static boolean suppressDrawPenalties(Entity shooter, ShotProfile profile) {
        if (!(shooter instanceof Player player)) {
            return false;
        }
        var held = (player.level().isClientSide() ? CLIENT_GUNS : SERVER_GUNS).get(player);
        return held != null && player.getMainHandItem() == profile.itemStack()
                && player.getItemBySlot(EquipmentSlot.CHEST).is(ItemRegistry.SPELL_MARSHAL_ARMOR_COAT)
                && player.level().getGameTime() - held.drawnAt() < DRAW_WINDOW_TICKS;
    }

    public static boolean suppressMovementPenalty(Entity shooter) {
        return shooter instanceof LivingEntity living && living.isShiftKeyDown() && living.onGround()
                && living.getItemBySlot(EquipmentSlot.LEGS).is(ItemRegistry.SPELL_MARSHAL_ARMOR_LEGGINGS);
    }

    public static boolean reduceBlowback(LivingEntity shooter) {
        return shooter.isShiftKeyDown()
                && shooter.getItemBySlot(EquipmentSlot.FEET).is(ItemRegistry.SPELL_MARSHAL_ARMOR_BOOTS);
    }

    private static void updateHeldGun(Player player) {
        boolean client = player.level().isClientSide();
        var states = client ? CLIENT_GUNS : SERVER_GUNS;
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof GunItem)) {
            states.remove(player);
            return;
        }

        var previous = states.get(player);
        int slot = player.getInventory().selected;
        Long gunId = client ? GeoItem.getId(stack) : null;
        if (Objects.equals(gunId, Long.MAX_VALUE)) {
            gunId = null;
        }
        long now = player.level().getGameTime();
        boolean changed = previous == null || previous.slot() != slot || previous.stack().getItem() != stack.getItem();
        if (!changed) {
            // クライアントのインベントリ同期は、弾数が変わっただけでもスタックを置き換える。
            changed = client
                    ? previous.gunId() != null && gunId != null && !Objects.equals(previous.gunId(), gunId)
                    : previous.stack() != stack;
        }
        if (changed) {
            var current = new HeldGun(slot, stack, gunId, now);
            states.put(player, current);
        } else if (client && gunId != null && !Objects.equals(previous.gunId(), gunId)) {
            var current = new HeldGun(slot, stack, gunId, previous.drawnAt());
            states.put(player, current);
        }
    }

    private record HeldGun(int slot, ItemStack stack, Long gunId, long drawnAt) {
    }
}
