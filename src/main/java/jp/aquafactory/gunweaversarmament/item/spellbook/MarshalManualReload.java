package jp.aquafactory.gunweaversarmament.item.spellbook;

import io.redspace.irons_artifice.data.ReloadResult;
import io.redspace.irons_artifice.item.GunplayManager;
import jp.aquafactory.gunweaversarmament.mixin.GunplayAmmoInvoker;
import io.redspace.irons_artifice.item.ReloadState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

public final class MarshalManualReload {
    private static final ThreadLocal<AmmoSource> CURRENT = new ThreadLocal<>();

    private MarshalManualReload() {
    }

    public static ReloadResult start(ServerPlayer player, ItemStack gun, Supplier<ReloadResult> original) {
        if (!canUse(player, gun)) {
            return original.get();
        }
        var result = withSource(new AmmoSource(player, Phase.START), original);
        if (result == ReloadResult.STARTING_RELOAD) {
            mark(player, gun, ReloadState.get(gun));
        }
        return result;
    }

    public static ReloadResult finish(LivingEntity living, ItemStack gun, boolean manual, Supplier<ReloadResult> original) {
        if (manual && living instanceof ServerPlayer player && canUse(player, gun)) {
            return withSource(new AmmoSource(player, Phase.FINISH), original);
        }
        return original.get();
    }

    public static ReloadResult withoutStartSource(Supplier<ReloadResult> original) {
        // Q's の Showdown は開始処理の途中で別の装填処理を呼び出す。
        var source = CURRENT.get();
        return source != null && source.phase == Phase.START ? withSource(null, original) : original.get();
    }

    public static boolean hasReserveRound(ServerPlayer player) {
        return withSource(new AmmoSource(player, Phase.JOINT_MAGAZINE),
                () -> GunplayManager.countBullets(player) > 0);
    }

    public static boolean consumeReserveRound(ServerPlayer player) {
        return withSource(new AmmoSource(player, Phase.JOINT_MAGAZINE), () -> {
            if (GunplayManager.countBullets(player) <= 0) {
                return false;
            }
            GunplayAmmoInvoker.gunweaversarmament$consumeBullets(player, 1);
            return true;
        });
    }

    public static HudAmmo countForHud(Player player, IntSupplier original) {
        var source = new AmmoSource(player, Phase.HUD);
        int displayedRounds = withSource(source, original::getAsInt);
        return new HudAmmo(displayedRounds, source.physicalRounds, MarshalManualAmmo.available(source.book),
                MarshalManualAmmo.stored(source.book).prioritizeManual());
    }

    public static int addAvailable(Player player, int physicalRounds) {
        var source = sourceFor(player);
        if (source == null) {
            return physicalRounds;
        }
        source.physicalRounds = physicalRounds;
        return (int) Math.min(Integer.MAX_VALUE, (long) physicalRounds + MarshalManualAmmo.available(source.book));
    }

    public static void consume(Player player, int requested, IntConsumer original) {
        var source = sourceFor(player);
        if (source == null || (source.phase != Phase.FINISH && source.phase != Phase.JOINT_MAGAZINE)
                || requested <= 0 || source.book.isEmpty()) {
            original.accept(requested);
            return;
        }
        int fromBook = MarshalManualAmmo.available(source.book);
        if (MarshalManualAmmo.stored(source.book).prioritizeManual()) {
            fromBook = Math.min(fromBook, requested);
            MarshalManualAmmo.consume(source.book, fromBook);
            original.accept(requested - fromBook);
        } else {
            GunplayManager.countBullets(player);
            if (source.physicalRounds < 0) {
                original.accept(requested);
                return;
            }
            int fromInventory = Math.min(requested, source.physicalRounds);
            original.accept(fromInventory);
            MarshalManualAmmo.consume(source.book, Math.min(fromBook, requested - fromInventory));
        }
    }

    public static boolean isManual(LivingEntity living, ItemStack gun, ReloadState state) {
        // mixinはIDE上でキャストが不要な警告を出すので抑制.
        //noinspection ConstantValue
        return living instanceof ServerPlayer player && state != null
                && ((ManualReloadState) (Object) state).gunweaversarmament$isOwnedBy(player, gun);
    }

    public static void mark(ServerPlayer player, ItemStack gun, ReloadState state) {
        if (state != null) {
            ((ManualReloadState) (Object) state).gunweaversarmament$setOwner(player, gun);
        }
    }

    private static boolean canUse(ServerPlayer player, ItemStack gun) {
        return player.isAlive() && !player.isSpectator() && !player.hasInfiniteMaterials()
                && player.getMainHandItem() == gun;
    }

    private static AmmoSource sourceFor(Player player) {
        var source = CURRENT.get();
        return source != null && source.player == player ? source : null;
    }

    private static <T> T withSource(AmmoSource source, Supplier<T> action) {
        var previous = CURRENT.get();
        CURRENT.set(source);
        try {
            return action.get();
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }

    public interface ManualReloadState {
        void gunweaversarmament$setOwner(ServerPlayer player, ItemStack gun);

        boolean gunweaversarmament$isOwnedBy(ServerPlayer player, ItemStack gun);
    }

    public record HudAmmo(int displayedRounds, int physicalRounds, int bookRounds, boolean prioritizeManual) {
    }

    private enum Phase {
        START, FINISH, HUD, JOINT_MAGAZINE
    }

    private static final class AmmoSource {
        private final Player player;
        private final Phase phase;
        private final ItemStack book;
        private int physicalRounds = -1;

        private AmmoSource(Player player, Phase phase) {
            this.player = player;
            this.phase = phase;
            this.book = MarshalManualAmmo.equipped(player);
        }
    }
}
