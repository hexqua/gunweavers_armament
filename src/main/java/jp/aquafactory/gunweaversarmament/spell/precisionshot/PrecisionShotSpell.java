package jp.aquafactory.gunweaversarmament.spell.precisionshot;

import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.data.ValueModifier;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

public final class PrecisionShotSpell extends AbstractGunweavingSpell {
    private static final float MULTI_PROJECTILE_MIN_SPREAD = 0.1F;
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "precision_shot");
    private final DefaultConfig config = new DefaultConfig()
            .setSchoolResource(GunweavingSchoolRegistry.GUNWEAVING.getId())
            .setMinRarity(SpellRarity.UNCOMMON)
            .setMaxLevel(5)
            .setCooldownSeconds(5)
            .build();

    public PrecisionShotSpell() {
        baseSpellPower = 0;
        spellPowerPerLevel = 15;
        baseManaCost = 25;
        manaCostPerLevel = 10;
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
        return List.of(Component.translatable("ui.gunweaversarmament.tooltip.require_ammo"),
                Component.translatable("ui.gunweaversarmament.tooltip.bullet_spread_bonus",
                        Utils.stringTruncation(spreadPercent(spellLevel, caster), 1)),
                Component.translatable("ui.gunweaversarmament.tooltip.bullet_spread_limit",
                        Utils.stringTruncation(MULTI_PROJECTILE_MIN_SPREAD, 1)));
    }

    @Override
    protected @Nullable Component checkShotConditions(ServerPlayer player, ItemStack stack, GunItem gun) {
        return checkShotAmmo(player, GunplayManager.compose(player, gun.getGun(), stack));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData magicData) {
        if (caster instanceof ServerPlayer player
                && fireGun(player, magicData, shotOptions(), new PrecisionShot(spreadPercent(spellLevel, player) / 100.0F))) {
            super.onCast(level, spellLevel, caster, source, magicData);
        }
    }

    private float spreadPercent(int spellLevel, @Nullable LivingEntity caster) {
        return Math.clamp(100.0F - getSpellPower(spellLevel, caster), 0.0F, 100.0F);
    }

    private record PrecisionShot(float multiplier) implements GunweavingShotEffect {
        @Override
        public void apply(GunShootEvent.Pre event) {
            event.getShotProfile().modifyValue(ShotComponents.GRAVITY,
                    new ValueModifier(-1.0, ValueModifier.Operation.MULTIPLY_TOTAL));
        }

        @Override
        public Float spread(Entity shooter, ShotProfile profile) {
            float baseSpread = Math.max(0.0F, (float) profile.value(ShotComponents.SPREAD));
            if (shooter.isCrouching()) {
                // Artifice と同じしゃがみ補正を、姿勢以外の拡散ペナルティを加える前の値に適用する。
                baseSpread *= 0.667F;
            }
            float spread = baseSpread * multiplier;
            int count = Math.max(1, (int) Math.round(profile.value(ShotComponents.PROJECTILE_COUNT)));
            return count >= 2 ? Math.clamp(MULTI_PROJECTILE_MIN_SPREAD, spread, baseSpread)
                    : spread;
        }
    }
}
