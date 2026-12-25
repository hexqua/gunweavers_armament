package jp.aquafactory.gunweaversarmament.spell.quickbullet;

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
import jp.aquafactory.gunweaversarmament.spell.GunweavingShotEffect;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

public final class QuickBulletSpell extends AbstractGunweavingSpell {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "quick_bullet");
    private final DefaultConfig config = new DefaultConfig()
            .setSchoolResource(GunweavingSchoolRegistry.GUNWEAVING.getId())
            .setMinRarity(SpellRarity.RARE)
            .setMaxLevel(8)
            .setCooldownSeconds(0.5)
            .build();

    public QuickBulletSpell() {
        baseSpellPower = 0;
        spellPowerPerLevel = 5;
        baseManaCost = 20;
        manaCostPerLevel = 2;
        castTime = 0;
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
        return CastType.INSTANT;
    }

    @Override
    protected OrdinaryFireDuringCast ordinaryFireDuringCast() {
        return OrdinaryFireDuringCast.INTERRUPT;
    }

    @Override
    public int getManaCost(int level) {
        return Math.max(0, super.getManaCost(level));
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundRegistry.WEAVING_QUICK.get());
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
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(Component.translatable("ui.gunweaversarmament.tooltip.free_ammo"),
                Component.translatable("ui.gunweaversarmament.tooltip.damage",
                        Utils.stringTruncation(damagePercent(spellLevel, caster), 1)));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData magicData) {
        if (caster instanceof ServerPlayer player) {
            float damageMultiplier = damagePercent(spellLevel, player) / 100.0F;
            if (fireGun(player, magicData, shotOptions().free().withDamageAndRecoil(damageMultiplier, 1),
                    GunweavingShotEffect.NONE)) {
                super.onCast(level, spellLevel, caster, source, magicData);
            }
        }
    }

    private float damagePercent(int spellLevel, @Nullable LivingEntity caster) {
        float scaledPower = getSpellPower(spellLevel, caster);
        float levelBonus = Math.clamp(scaledPower, 0.0F, 55.0F);
        float overflowBonus = Math.clamp((scaledPower - 55.0F) / 5.0F, 0.0F, 10.0F);
        return 30.0F + levelBonus + overflowBonus;
    }
}
