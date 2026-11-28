package jp.aquafactory.gunweaversarmament.mixin.client;

import io.redspace.irons_artifice.client.RecoilManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = RecoilManager.class, remap = false)
public interface RecoilManagerAccessor {
    @Accessor("pitch")
    static float getPitch() {
        throw new AssertionError();
    }

    @Accessor("pitch")
    static void setPitch(float pitch) {
        throw new AssertionError();
    }

    @Accessor("yaw")
    static float getYaw() {
        throw new AssertionError();
    }

    @Accessor("yaw")
    static void setYaw(float yaw) {
        throw new AssertionError();
    }
}
