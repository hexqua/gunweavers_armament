package jp.aquafactory.gunweaversarmament.datagen;

import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.SoundRegistry;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.common.data.SoundDefinition.SoundType;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.common.data.SoundDefinitionsProvider;

final class SoundDataProvider extends SoundDefinitionsProvider {
    SoundDataProvider(PackOutput output, ExistingFileHelper helper) {
        super(output, GunweaversArmament.MODID, helper);
    }

    @Override
    public void registerSounds() {
        var castSound = SoundRegistry.GUNWEAVE_CAST;
        add(castSound.getId(), definition()
                .subtitle("subtitle.gunweaversarmament.sound.gunweave_cast")
                .with(sound(castSound.getId())));
        var reloadSound = SoundRegistry.WEAVING_RELOAD;
        add(reloadSound.getId(), definition()
                .subtitle("subtitle.gunweaversarmament.sound.weaving_reload")
                .with(sound(reloadSound.getId())));
        var quickSound = SoundRegistry.WEAVING_QUICK;
        add(quickSound.getId(), definition()
                .subtitle("subtitle.gunweaversarmament.sound.weaving_quick")
                .with(sound(quickSound.getId())));
        var coinSound = SoundRegistry.WEAVING_COIN;
        add(coinSound.getId(), definition()
                .subtitle("subtitle.gunweaversarmament.sound.weaving_coin")
                .with(sound(coinSound.getId())));
        add(SoundRegistry.GUNWEAVERS_ACCEL.getId(), definition()
                .subtitle("subtitle.gunweaversarmament.sound.gunweavers_accel")
                .with(sound(SoundEvents.ENCHANTMENT_TABLE_USE.getLocation(), SoundType.EVENT)));
        add(SoundRegistry.HIT_FRAGILE.getId(), definition()
                .subtitle("subtitle.gunweaversarmament.sound.hit_fragile")
                .with(sound(SoundEvents.ANVIL_LAND.getLocation(), SoundType.EVENT)));
    }
}
