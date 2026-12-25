package jp.aquafactory.gunweaversarmament.spell.attachfragile;

import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import io.redspace.ironsspellbooks.api.util.Utils;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.GunweavingSchoolRegistry;
import jp.aquafactory.gunweaversarmament.registry.SoundRegistry;
import jp.aquafactory.gunweaversarmament.spell.AbstractGunweavingSpell;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

public final class AttachFragileSpell extends AbstractGunweavingSpell {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "attach_fragile");
    private final DefaultConfig config = new DefaultConfig()
            .setSchoolResource(GunweavingSchoolRegistry.GUNWEAVING.getId())
            .setMinRarity(SpellRarity.RARE)
            .setMaxLevel(8)
            .setCooldownSeconds(30)
            .build();

    public AttachFragileSpell() {
        baseSpellPower = 0;
        spellPowerPerLevel = 5;
        baseManaCost = 50;
        manaCostPerLevel = 10;
        castTime = 20;
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(
                Component.translatable("ui.gunweaversarmament.tooltip.free_ammo"),
                Component.translatable("ui.gunweaversarmament.tooltip.fragile_amplifier",
                        Utils.stringTruncation(100 * getFragileAmplifierRate(spellLevel, caster), 1)),
                Component.translatable("ui.irons_spellbooks.duration", Utils.timeFromTicks(getDurationTick(), 1))
        );
    }

    private float getFragileAmplifierRate(int spellLevel, LivingEntity caster) {
        // 最低倍率を保証する。
        return Math.max(1.2f, 1.2f + getSpellPower(spellLevel, caster) / 100.0f);
    }

    private int getDurationTick() {
        return 20 * 20;
    }

    @Override
    public ResourceLocation getSpellResource() {
        return ID;
    }

    @Override
    public DefaultConfig getDefaultConfig() {
        return config;
    }

    @Override
    public CastType getCastType() {
        return CastType.LONG;
    }

    @Override
    protected OrdinaryFireDuringCast ordinaryFireDuringCast() {
        return OrdinaryFireDuringCast.INTERRUPT;
    }

    @Override
    public Optional<SoundEvent> getCastStartSound() {
        return Optional.of(SoundRegistry.GUNWEAVE_CAST.get());
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.empty();
    }

    @Override
    public AnimationHolder getCastStartAnimation() {
        return AnimationHolder.none();
    }

    @Override
    public AnimationHolder getCastFinishAnimation() {
        return AnimationHolder.none();
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData magicData) {
        if (caster instanceof ServerPlayer player) {
            fireGun(player, magicData, shotOptions().free(),
                    new AttachFragileShot(getFragileAmplifierRate(spellLevel, player), getDurationTick()));
        }
        super.onCast(level, spellLevel, caster, source, magicData);
    }
}
