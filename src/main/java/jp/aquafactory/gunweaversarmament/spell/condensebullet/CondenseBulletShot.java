package jp.aquafactory.gunweaversarmament.spell.condensebullet;

import io.redspace.irons_artifice.damage.DamageSources;
import io.redspace.irons_artifice.data.ComponentType;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.data.ValueModifier;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.GunItem;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.compat.AssortieReserveAmmo;
import jp.aquafactory.gunweaversarmament.registry.GunweavingSchoolRegistry;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShotEffect;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = GunweaversArmament.MODID)
public final class CondenseBulletShot implements GunweavingShotEffect {
    private static final ComponentType<Boolean> APPLY_RESISTANCE = new ComponentType<>(
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "condense_bullet_resistance"), () -> false);
    private static final ResourceLocation SPELL_IMBUEMENT_COUNT =
            ResourceLocation.fromNamespaceAndPath("artificesassortie", "spell_imbuement_count");
    private static final ResourceLocation SPELLBOUND_ARMS_MODULE_COUNT =
            ResourceLocation.fromNamespaceAndPath("apprenticecodex", "spellbound_arms_module_count");

    private final float spellPower;
    private long reserveToConsume;

    CondenseBulletShot(float spellPower) {
        this.spellPower = spellPower;
    }

    static boolean hasAmmo(ServerPlayer player, ItemStack gun) {
        return !GunItem.getMagazine(gun).isEmpty() || AssortieReserveAmmo.count(player, gun) > 0;
    }

    static double damagePercent(float spellPower) {
        return 100.0 + spellPower * 0.5;
    }

    static double extraRoundPercent(float spellPower) {
        return Math.min(30.0, spellPower * 0.2);
    }

    static double remainingAmmoDamagePercent(float spellPower, int loaded, long reserve) {
        long extraRounds = Math.max(0, Math.max(0, loaded) + reserve - 1);
        double effectiveExtraRounds = 6.0 * extraRounds / (6.0 + extraRounds);
        return Math.max(0.0, 100.0 + effectiveExtraRounds * extraRoundPercent(spellPower));
    }

    @Override
    public @Nullable Component validate(ServerPlayer shooter, ShotProfile profile, EventPriority priority) {
        return priority == EventPriority.HIGH && !hasAmmo(shooter, profile.itemStack())
                ? CondenseBulletSpell.insufficientAmmo(shooter) : null;
    }

    @Override
    public void prepare(ServerPlayer shooter, ShotProfile profile) {
        ItemStack gun = profile.itemStack();
        var magazine = GunItem.getMagazine(gun);
        reserveToConsume = AssortieReserveAmmo.count(shooter, gun);
        double baseMultiplier = Math.max(0.0, damagePercent(spellPower) / 100.0);
        double roundMultiplier = remainingAmmoDamagePercent(spellPower, magazine.count(), reserveToConsume) / 100.0;
        profile.modifyValue(ShotComponents.DAMAGE,
                new ValueModifier(baseMultiplier * roundMultiplier - 1.0, ValueModifier.Operation.MULTIPLY_TOTAL));
        if (!hasModifier(profile, SPELL_IMBUEMENT_COUNT) && !hasModifier(profile, SPELLBOUND_ARMS_MODULE_COUNT)) {
            profile.components().set(APPLY_RESISTANCE, true);
        }

        // 凝縮に使った弾は、通常射撃の消費免除にかかわらず消費する。
        if (!magazine.isEmpty()) {
            GunItem.setMagazine(gun, magazine.with(0));
        }
    }

    @Override
    public void finish(ServerPlayer shooter, ItemStack gun) {
        // Juggling Reload が最終弾を判定する前に、予備弾の消費を確定する。
        if (reserveToConsume > 0) {
            AssortieReserveAmmo.consume(shooter, gun, reserveToConsume);
        }
    }

    private static boolean hasModifier(ShotProfile profile, ResourceLocation id) {
        var type = profile.components().findType(id);
        return type != null && profile.peek(type) instanceof Integer count && count > 0;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void applyResistance(LivingIncomingDamageEvent event) {
        var source = event.getSource();
        if (event.getEntity().level().isClientSide() || !source.is(DamageSources.BULLET_DAMAGE_TYPE)
                || !(source.getDirectEntity() instanceof Bullet bullet)
                || !bullet.getProfile().peek(APPLY_RESISTANCE)) {
            return;
        }
        float multiplier = io.redspace.ironsspellbooks.damage.DamageSources.getResist(
                event.getEntity(), GunweavingSchoolRegistry.GUNWEAVING.get());
        event.setAmount(event.getAmount() * multiplier);
    }
}
