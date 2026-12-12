package jp.aquafactory.gunweaversarmament.item.spellbook;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.capabilities.magic.PlayerCooldowns;
import io.redspace.ironsspellbooks.compat.Curios;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.config.ServerConfig;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import jp.aquafactory.gunweaversarmament.registry.SoundRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

@EventBusSubscriber(modid = GunweaversArmament.MODID)
public final class FieldManualEffects {
    public static final TagKey<DamageType> BULLET_KILLS = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "field_manual_bullet_kills"));
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, GunweaversArmament.MODID);
    private static final Supplier<AttachmentType<Long>> LAST_TRIGGER_TICK =
            ATTACHMENTS.register("field_manual_last_trigger_tick", () -> AttachmentType.builder(() -> 0L).build());

    private FieldManualEffects() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBulletKill(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob) || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || !event.getSource().is(BULLET_KILLS)) {
            return;
        }

        long now = player.server.getWorldData().overworldData().getGameTime();
        long interval = 20L * ServerConfig.value(ServerConfig.SPELLBOOKS.fieldManualCooldownSeconds);
        if (interval > 0 && player.hasData(LAST_TRIGGER_TICK) && now - player.getData(LAST_TRIGGER_TICK) < interval) {
            return;
        }

        var spellIds = equippedSpellIds(player);
        if (spellIds.isEmpty()) {
            return;
        }
        var cooldowns = MagicData.getPlayerMagicData(player).getPlayerCooldowns();
        if (advanceCooldowns(cooldowns, spellIds)) {
            player.setData(LAST_TRIGGER_TICK, now);
            cooldowns.syncToPlayer(player);
            player.playNotifySound(SoundRegistry.GUNWEAVERS_ACCEL.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    private static Set<String> equippedSpellIds(ServerPlayer player) {
        var spellIds = new HashSet<String>();
        CuriosApi.getCuriosInventory(player).ifPresent(inventory -> {
            for (var slot : inventory.findCurios(Curios.SPELLBOOK_SLOT)) {
                var stack = slot.stack();
                if (stack.is(ItemRegistry.GUNWEAVERS_FIELD_MANUAL) && ISpellContainer.isSpellContainer(stack)) {
                    for (var spellSlot : ISpellContainer.get(stack).getActiveSpells()) {
                        var spell = spellSlot.getSpell();
                        if (spell != SpellRegistry.none()) {
                            spellIds.add(spell.getSpellId());
                        }
                    }
                }
            }
        });
        return spellIds;
    }

    private static boolean advanceCooldowns(PlayerCooldowns cooldowns, Set<String> spellIds) {
        long fixed = 20L * ServerConfig.value(ServerConfig.SPELLBOOKS.fieldManualFlatReductionSeconds);
        int percent = ServerConfig.value(ServerConfig.SPELLBOOKS.fieldManualRemainingReductionPercent);
        boolean changed = false;
        for (String spellId : spellIds) {
            var cooldown = cooldowns.getSpellCooldowns().get(spellId);
            if (cooldown == null || cooldown.getCooldownRemaining() <= 0) {
                continue;
            }
            int remaining = cooldown.getCooldownRemaining();
            int reduction = (int) Math.min(remaining, fixed + (long) remaining * percent / 100);
            if (reduction == 0) {
                continue;
            }
            if (reduction == remaining) {
                cooldowns.removeCooldown(spellId);
            } else {
                cooldown.decrementBy(reduction);
            }
            changed = true;
        }
        return changed;
    }
}
