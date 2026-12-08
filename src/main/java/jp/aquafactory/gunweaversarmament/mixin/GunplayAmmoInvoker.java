package jp.aquafactory.gunweaversarmament.mixin;

import io.redspace.irons_artifice.item.GunplayManager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = GunplayManager.class, remap = false)
public interface GunplayAmmoInvoker {
    @Invoker("consumeBullets")
    static void gunweaversarmament$consumeBullets(Player player, int rounds) {
        throw new AssertionError();
    }
}
