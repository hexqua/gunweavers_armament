package jp.aquafactory.gunweaversarmament.registry;

import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SoundRegistry {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, GunweaversArmament.MODID);
    private static final ResourceLocation GUNWEAVE_CAST_ID =
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "gunweave_cast");
    public static final DeferredHolder<SoundEvent, SoundEvent> GUNWEAVE_CAST =
            SOUNDS.register(GUNWEAVE_CAST_ID.getPath(), () -> SoundEvent.createVariableRangeEvent(GUNWEAVE_CAST_ID));
    private static final ResourceLocation WEAVING_RELOAD_ID =
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "weaving_reload");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEAVING_RELOAD =
            SOUNDS.register(WEAVING_RELOAD_ID.getPath(), () -> SoundEvent.createVariableRangeEvent(WEAVING_RELOAD_ID));
    private static final ResourceLocation WEAVING_QUICK_ID =
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "weaving_quick");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEAVING_QUICK =
            SOUNDS.register(WEAVING_QUICK_ID.getPath(), () -> SoundEvent.createVariableRangeEvent(WEAVING_QUICK_ID));
    private static final ResourceLocation WEAVING_COIN_ID =
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "weaving_coin");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEAVING_COIN =
            SOUNDS.register(WEAVING_COIN_ID.getPath(), () -> SoundEvent.createVariableRangeEvent(WEAVING_COIN_ID));
    private static final ResourceLocation GUNWEAVERS_ACCEL_ID =
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "gunweavers_accel");
    public static final DeferredHolder<SoundEvent, SoundEvent> GUNWEAVERS_ACCEL =
            SOUNDS.register(GUNWEAVERS_ACCEL_ID.getPath(), () -> SoundEvent.createVariableRangeEvent(GUNWEAVERS_ACCEL_ID));
    private static final ResourceLocation HIT_FRAGILE_ID =
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "hit_fragile");
    public static final DeferredHolder<SoundEvent, SoundEvent> HIT_FRAGILE =
            SOUNDS.register(HIT_FRAGILE_ID.getPath(), () -> SoundEvent.createVariableRangeEvent(HIT_FRAGILE_ID));

    private SoundRegistry() {
    }
}
