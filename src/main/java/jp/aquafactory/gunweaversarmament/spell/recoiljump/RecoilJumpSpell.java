package jp.aquafactory.gunweaversarmament.spell.recoiljump;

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
import jp.aquafactory.gunweaversarmament.spell.AbstractGunweavingSpell;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShotEffect;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShotOptions.FireDelay;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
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
        var blowbackFailure = checkBlowback(profile);
        return blowbackFailure != null ? blowbackFailure : checkShotAmmo(player, profile);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData magicData) {
        if (caster instanceof ServerPlayer player
                && fireGun(player, magicData, shotOptions(), new JumpShot(blowbackPercent(spellLevel, player) / 100.0F))) {
            super.onCast(level, spellLevel, caster, source, magicData);
        }
    }

    private float blowbackPercent(int spellLevel, @Nullable LivingEntity caster) {
        return 100.0F + getSpellPower(spellLevel, caster);
    }

    private static @Nullable Component checkBlowback(ShotProfile profile) {
        if ((float) profile.value(ShotComponents.CHARACTER_BLOWBACK) > 0) {
            return null;
        }
        return Component.translatable("ui.gunweaversarmament.no_blowback", profile.itemStack().getHoverName());
    }

    private record JumpShot(float multiplier) implements GunweavingShotEffect {
        private static final Vec3 DOWN = new Vec3(0, -1, 0);

        @Override
        public Vec3 direction(Vec3 look) {
            return DOWN;
        }

        @Override
        public @Nullable Component validate(ServerPlayer shooter, ShotProfile profile, EventPriority priority) {
            return priority == EventPriority.LOWEST ? checkBlowback(profile) : null;
        }

        @Override
        public void apply(GunShootEvent.Pre event) {
            event.setDirection(DOWN);
            event.getShotProfile().modifyValue(ShotComponents.CHARACTER_BLOWBACK,
                    new ValueModifier(multiplier - 1.0, ValueModifier.Operation.MULTIPLY_TOTAL));
        }
    }
}
