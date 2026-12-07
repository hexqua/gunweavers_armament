package jp.aquafactory.gunweaversarmament.mixin;

import io.redspace.irons_artifice.item.ReloadState;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualReload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.lang.ref.WeakReference;
import java.util.UUID;

@Mixin(value = ReloadState.class, remap = false)
abstract class ManualReloadStateMixin implements MarshalManualReload.ManualReloadState {
    @Unique
    private UUID gunweaversarmament$owner;
    @Unique
    private WeakReference<ItemStack> gunweaversarmament$gun;

    @Override
    public void gunweaversarmament$setOwner(ServerPlayer player, ItemStack gun) {
        gunweaversarmament$owner = player.getUUID();
        gunweaversarmament$gun = new WeakReference<>(gun);
    }

    @Override
    public boolean gunweaversarmament$isOwnedBy(ServerPlayer player, ItemStack gun) {
        return player.getUUID().equals(gunweaversarmament$owner) && gunweaversarmament$gun.get() == gun;
    }
}
