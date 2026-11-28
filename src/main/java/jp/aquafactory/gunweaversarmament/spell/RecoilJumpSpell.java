package jp.aquafactory.gunweaversarmament.spell;

import io.redspace.irons_artifice.api.AmmoEvent;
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
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class RecoilJumpSpell extends AbstractGunweavingSpell {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "recoil_jump");
    private final DefaultConfig config = new DefaultConfig()
            .setSchoolResource(GunweavingSchoolRegistry.GUNWEAVING.getId())
            .setMinRarity(SpellRarity.UNCOMMON)
            .setMaxLevel(6)
            .setCooldownSeconds(2)
            .build();

    public RecoilJumpSpell() {
        baseSpellPower = 0;
        spellPowerPerLevel = 10;
        baseManaCost = 15;
        manaCostPerLevel = 3;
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
    protected FireDelay fireDelay() {
        return FireDelay.IGNORE;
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
                Component.translatable("ui.gunweaversarmament.tooltip.blowback_rate",
                        Utils.stringTruncation(blowbackPercent(spellLevel, caster), 1)));
    }

    @Override
    protected @Nullable Component checkShotConditions(ServerPlayer player, ItemStack stack, GunItem gun) {
        var profile = GunplayManager.compose(player, gun.getGun(), stack);
        var blowbackFailure = GunweavingShot.checkBlowback(profile);
        if (blowbackFailure != null) {
            return blowbackFailure;
        }

        // 空の弾倉でも、Assortie のように予備弾を選べる銃は詠唱できる。
        if (profile.magazineContents().isEmpty()
                && NeoForge.EVENT_BUS.post(new AmmoEvent.Amount(player, profile, 1)).getAmmoToConsume() > 0) {
            return Component.translatable("ui.gunweaversarmament.insufficient_ammo", getDisplayName(player));
        }
        return null;
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData magicData) {
        if (caster instanceof ServerPlayer player
                && fireGun(player, magicData, Ammunition.NORMAL, blowbackPercent(spellLevel, player) / 100.0F)) {
            super.onCast(level, spellLevel, caster, source, magicData);
        }
    }

    private float blowbackPercent(int spellLevel, @Nullable LivingEntity caster) {
        return 100.0F + getSpellPower(spellLevel, caster);
    }
}
