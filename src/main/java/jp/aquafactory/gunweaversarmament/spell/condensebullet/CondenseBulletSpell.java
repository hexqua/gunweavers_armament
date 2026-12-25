package jp.aquafactory.gunweaversarmament.spell.condensebullet;

import io.redspace.irons_artifice.item.GunItem;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import io.redspace.ironsspellbooks.api.util.Utils;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.compat.AssortieReserveAmmo;
import jp.aquafactory.gunweaversarmament.registry.GunweavingSchoolRegistry;
import jp.aquafactory.gunweaversarmament.registry.SoundRegistry;
import jp.aquafactory.gunweaversarmament.registry.SpellRegistry;
import jp.aquafactory.gunweaversarmament.spell.AbstractGunweavingSpell;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

public final class CondenseBulletSpell extends AbstractGunweavingSpell {
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "condense_bullet");
    private final DefaultConfig config = new DefaultConfig()
            .setSchoolResource(GunweavingSchoolRegistry.GUNWEAVING.getId())
            .setMinRarity(SpellRarity.COMMON)
            .setMaxLevel(10)
            .setCooldownSeconds(5)
            .build();

    public CondenseBulletSpell() {
        baseSpellPower = 10;
        spellPowerPerLevel = 10;
        baseManaCost = 50;
        manaCostPerLevel = 10;
        castTime = 20;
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
    public List<MutableComponent> getUniqueInfo(int spellLevel, @Nullable LivingEntity caster) {
        float power = getSpellPower(spellLevel, caster);
        return List.of(Component.translatable("ui.gunweaversarmament.tooltip.require_ammo"),
                Component.translatable("ui.gunweaversarmament.tooltip.damage",
                        Utils.stringTruncation(CondenseBulletShot.damagePercent(power), 1)),
                ammoDamageInfo(caster, power));
    }

    private static MutableComponent ammoDamageInfo(@Nullable LivingEntity caster, float power) {
        if (caster instanceof Player player) {
            ItemStack gun = player.getMainHandItem();
            if (gun.getItem() instanceof GunItem) {
                double percent = CondenseBulletShot.remainingAmmoDamagePercent(power,
                        GunItem.getMagazine(gun).count(), AssortieReserveAmmo.count(player, gun));
                return Component.translatable("ui.gunweaversarmament.tooltip.damage_per_ammo",
                        Utils.stringTruncation(percent, 2));
            }
        }
        return Component.translatable("ui.gunweaversarmament.tooltip.damage_per_ammo.no_gun",
                Utils.stringTruncation(CondenseBulletShot.extraRoundPercent(power), 1));
    }

    @Override
    protected @Nullable Component checkShotConditions(ServerPlayer player, ItemStack stack, GunItem gun) {
        return CondenseBulletShot.hasAmmo(player, stack) ? null : insufficientAmmo(player);
    }

    static Component insufficientAmmo(ServerPlayer player) {
        return Component.translatable("ui.gunweaversarmament.insufficient_ammo",
                SpellRegistry.CONDENSE_BULLET.get().getDisplayName(player));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData magicData) {
        if (caster instanceof ServerPlayer player
                && fireGun(player, magicData, shotOptions().free(), new CondenseBulletShot(getSpellPower(spellLevel, player)))) {
            super.onCast(level, spellLevel, caster, source, magicData);
        }
    }
}
