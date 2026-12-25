package jp.aquafactory.gunweaversarmament.spell;

import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.irons_artifice.gun.ShotProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import org.jetbrains.annotations.Nullable;

/** 一射にだけ適用する処理。IA の消費判定とイベント順を維持する。 */
public interface GunweavingShotEffect {
    GunweavingShotEffect NONE = new GunweavingShotEffect() {};

    default @Nullable Component validate(ServerPlayer shooter, ShotProfile profile, EventPriority priority) {
        return null;
    }

    default boolean pay(ServerPlayer shooter, ShotProfile profile) {
        return true;
    }

    default void prepare(ServerPlayer shooter, ShotProfile profile) {}

    default void apply(GunShootEvent.Pre event) {}

    default void finish(ServerPlayer shooter, ItemStack gun) {}

    default Vec3 direction(Vec3 look) {
        return look;
    }

    default @Nullable Float spread(Entity shooter, ShotProfile profile) {
        return null;
    }
}
