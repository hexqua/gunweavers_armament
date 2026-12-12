package jp.aquafactory.gunweaversarmament.item.spellbook;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.config.ServerConfig;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

@EventBusSubscriber(modid = GunweaversArmament.MODID)
public final class MarshalManualAmmo {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GunweaversArmament.MODID);
    private static final Ammo EMPTY = new Ammo(0, false);
    private static final Map<ServerPlayer, Generation> GENERATION = new WeakHashMap<>();
    private static final Supplier<DataComponentType<Ammo>> AMMO =
            COMPONENTS.registerComponentType("marshal_manual_ammo", builder -> builder
                    .persistent(RecordCodecBuilder.create(instance -> instance.group(
                            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("rounds", 0).forGetter(Ammo::rounds),
                            Codec.BOOL.optionalFieldOf("prioritize_manual", false).forGetter(Ammo::prioritizeManual)
                    ).apply(instance, Ammo::new)))
                    .networkSynchronized(StreamCodec.composite(
                            ByteBufCodecs.VAR_INT, Ammo::rounds,
                            ByteBufCodecs.BOOL, Ammo::prioritizeManual,
                            Ammo::new)));

    private MarshalManualAmmo() {
    }

    public static boolean isManual(ItemStack stack) {
        return stack.is(ItemRegistry.MARSHALS_SPELL_MANUAL);
    }

    public static ItemStack equipped(Player player) {
        var stack = Utils.getPlayerSpellbookStack(player);
        return stack != null && isManual(stack) ? stack : ItemStack.EMPTY;
    }

    public static int capacity() {
        return ServerConfig.value(ServerConfig.SPELLBOOKS.capacity);
    }

    public static Ammo stored(ItemStack stack) {
        return stack.getOrDefault(AMMO.get(), EMPTY);
    }

    public static int available(ItemStack stack) {
        return Math.clamp(stored(stack).rounds(), 0, capacity());
    }

    static boolean toggle(ItemStack stack) {
        boolean priority = !stored(stack).prioritizeManual();
        stack.set(AMMO.get(), new Ammo(available(stack), priority));
        return priority;
    }

    static void consume(ItemStack stack, int rounds) {
        if (rounds > 0) {
            stack.set(AMMO.get(), new Ammo(available(stack) - rounds, stored(stack).prioritizeManual()));
        }
    }

    @SubscribeEvent
    public static void generate(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        var book = equipped(player);
        if (book.isEmpty() || !player.isAlive() || player.isSpectator()) {
            GENERATION.remove(player);
            return;
        }

        var ammo = stored(book);
        int rounds = available(book);
        if (rounds != ammo.rounds()) {
            book.set(AMMO.get(), new Ammo(rounds, ammo.prioritizeManual()));
        }

        long now = player.serverLevel().getGameTime();
        var previous = GENERATION.get(player);
        if (previous == null || previous.book() != book || previous.level() != player.serverLevel()) {
            GENERATION.put(player, new Generation(book, player.serverLevel(), now));
            return;
        }
        if (now - previous.since() < 20L * ServerConfig.value(ServerConfig.SPELLBOOKS.intervalSeconds)) {
            return;
        }
        GENERATION.put(player, new Generation(book, player.serverLevel(), now));
        if (rounds >= capacity()) {
            return;
        }

        int cost = ServerConfig.value(ServerConfig.SPELLBOOKS.manaCost);
        var magic = MagicData.getPlayerMagicData(player);
        float mana = magic.getMana();
        if (mana < cost) {
            return;
        }
        if (cost > 0) {
            magic.setMana(mana - cost);
            if (magic.getMana() != mana) {
                PacketDistributor.sendToPlayer(player, new SyncManaPacket(magic));
            }
        }
        // 他 MOD がマナ変更イベントを取り消したり、消費量を差し替えたりできる。
        if (mana - magic.getMana() >= cost) {
            book.set(AMMO.get(), new Ammo(rounds + 1, ammo.prioritizeManual()));
        }
    }

    public record Ammo(int rounds, boolean prioritizeManual) {
    }

    private record Generation(ItemStack book, ServerLevel level, long since) {
    }
}
