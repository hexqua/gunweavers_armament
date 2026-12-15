package jp.aquafactory.gunweaversarmament.item.spellbook;

import io.redspace.irons_artifice.data.ReloadResult;
import io.redspace.irons_artifice.item.GunplayManager;
import jp.aquafactory.gunweaversarmament.compat.HeavyArtilleryReloadCost;
import jp.aquafactory.gunweaversarmament.compat.SpellbulletHudAmmo;
import jp.aquafactory.gunweaversarmament.mixin.GunplayAmmoInvoker;
import io.redspace.irons_artifice.item.ReloadState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.LongUnaryOperator;
import java.util.function.Supplier;

public final class MarshalManualReload {
    private static final ThreadLocal<AmmoSource> CURRENT = new ThreadLocal<>();

    private MarshalManualReload() {
    }

    public static ReloadResult start(ServerPlayer player, ItemStack gun, Supplier<ReloadResult> original) {
        if (!canUse(player, gun)) {
            return original.get();
        }
        var result = withSource(new AmmoSource(player, Phase.START, gun), original);
        if (result == ReloadResult.STARTING_RELOAD) {
            mark(player, gun, ReloadState.get(gun));
        }
        return result;
    }

    public static ReloadResult finish(LivingEntity living, ItemStack gun, boolean manual, Supplier<ReloadResult> original) {
        if (manual && living instanceof ServerPlayer player && canUse(player, gun)) {
            return withSource(new AmmoSource(player, Phase.FINISH, gun), original);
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

    public static int includeSpellbulletHudAmmo(Player player, int physicalRounds) {
        var source = sourceFor(player);
        // Spellbullet の早期リターンを補い、合計を Heavy Artillery の HUD 用換算に渡す。
        if (source != null && source.phase == Phase.HUD && source.physicalRounds < 0
                && MarshalManualAmmo.available(source.book) > 0 && SpellbulletHudAmmo.canIncludeManual(player)) {
            return addAvailable(player, physicalRounds);
        }
        return physicalRounds;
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

    public static int addSpellbulletNormalAmmo(Player player, int physicalRounds) {
        var source = spellbulletSourceFor(player);
        if (source == null) {
            return physicalRounds;
        }
        if (source.phase == Phase.JOINT_MAGAZINE) {
            source.physicalRounds = physicalRounds;
        } else {
            source.spellbulletPhysicalRounds = physicalRounds;
        }
        return (int) Math.min(Integer.MAX_VALUE, (long) physicalRounds + MarshalManualAmmo.available(source.book));
    }

    public static boolean paySpellbulletReloadCost(Player player, ItemStack gun, int slots, IntConsumer takePhysical) {
        var source = spellbulletFinishSource(player, gun);
        if (source == null || slots <= 0 || MarshalManualAmmo.available(source.book) == 0) {
            return false;
        }

        return HeavyArtilleryReloadCost.paySpellbulletReload(player, gun, slots, paid -> {
            long available = (long) source.spellbulletPhysicalRounds + MarshalManualAmmo.available(source.book);
            consumeSpellbulletAmmo(source, (int) Math.min(paid, available), takePhysical);
        });
    }

    public static int consumeSpellbulletReloadAmmo(Player player, ItemStack gun, int requested, IntConsumer takePhysical) {
        var source = spellbulletFinishSource(player, gun);
        if (source == null || requested <= 0) {
            takePhysical.accept(requested);
            return 0;
        }
        return consumeSpellbulletAmmo(source, requested, takePhysical);
    }

    private static int consumeSpellbulletAmmo(AmmoSource source, int requested, IntConsumer takePhysical) {
        int bookRequest = MarshalManualAmmo.stored(source.book).prioritizeManual()
                ? requested : Math.max(0, requested - source.spellbulletPhysicalRounds);
        int fromBook = Math.min(bookRequest, MarshalManualAmmo.available(source.book));
        takePhysical.accept(requested - fromBook);
        MarshalManualAmmo.consume(source.book, fromBook);
        return fromBook;
    }

    public static long takeAssortieReserveAmmo(Player player, long requested, LongUnaryOperator takePhysical) {
        var source = sourceFor(player);
        if (!(player instanceof ServerPlayer) || source == null || source.phase != Phase.FINISH
                || requested <= 0 || source.book.isEmpty()) {
            return takePhysical.applyAsLong(requested);
        }

        if (MarshalManualAmmo.stored(source.book).prioritizeManual()) {
            int fromBook = (int) Math.min(requested, MarshalManualAmmo.available(source.book));
            MarshalManualAmmo.consume(source.book, fromBook);
            return fromBook + takePhysical.applyAsLong(requested - fromBook);
        }

        long fromInventory = takePhysical.applyAsLong(requested);
        int fromBook = (int) Math.min(requested - fromInventory, MarshalManualAmmo.available(source.book));
        MarshalManualAmmo.consume(source.book, fromBook);
        return fromInventory + fromBook;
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

    private static AmmoSource spellbulletSourceFor(Player player) {
        var source = sourceFor(player);
        return player instanceof ServerPlayer serverPlayer && source != null
                && (source.phase == Phase.JOINT_MAGAZINE
                    || ((source.phase == Phase.START || source.phase == Phase.FINISH) && canUse(serverPlayer, source.gun)))
                && !source.book.isEmpty()
                && MarshalManualAmmo.equipped(player) == source.book ? source : null;
    }

    private static AmmoSource spellbulletFinishSource(Player player, ItemStack gun) {
        var source = spellbulletSourceFor(player);
        return source != null && source.phase == Phase.FINISH && source.gun == gun
                && source.spellbulletPhysicalRounds >= 0 ? source : null;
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
        private final ItemStack gun;
        private int physicalRounds = -1;
        private int spellbulletPhysicalRounds = -1;

        private AmmoSource(Player player, Phase phase) {
            this(player, phase, null);
        }

        private AmmoSource(Player player, Phase phase, ItemStack gun) {
            this.player = player;
            this.phase = phase;
            this.gun = gun;
            this.book = MarshalManualAmmo.equipped(player);
        }
    }
}
