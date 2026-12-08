package jp.aquafactory.gunweaversarmament.item.armor;

import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

public final class SpellMarshalGunEffects {
    public static final TagKey<EntityType<?>> MOUNTED_SHOOTING = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "spell_marshal_mounted_shooting"));
    public static final double SNEAK_BLOWBACK_MULTIPLIER = 0.25;

    private SpellMarshalGunEffects() {
    }

    public static @Nullable Entity shootingMount(Entity shooter) {
        if (!(shooter instanceof Player player)
                || !player.getItemBySlot(EquipmentSlot.CHEST).is(ItemRegistry.SPELL_MARSHAL_ARMOR_COAT)) {
            return null;
        }
        var vehicle = player.getVehicle();
        return vehicle != null && vehicle.getType().is(MOUNTED_SHOOTING) ? vehicle : null;
    }

    public static boolean suppressMovementPenalty(Entity shooter) {
        return shooter instanceof LivingEntity living && living.isShiftKeyDown() && living.onGround()
                && living.getItemBySlot(EquipmentSlot.LEGS).is(ItemRegistry.SPELL_MARSHAL_ARMOR_LEGGINGS);
    }

    public static boolean reduceBlowback(LivingEntity shooter) {
        return shooter.isShiftKeyDown()
                && shooter.getItemBySlot(EquipmentSlot.FEET).is(ItemRegistry.SPELL_MARSHAL_ARMOR_BOOTS);
    }
}
