package dev.nookofthedead;

import java.util.function.Supplier;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.StatFormatter;
import net.minecraft.stats.Stats;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The fallen world's own statistics (the quest book's, 2026-11-29: "技術的な障壁（数える手段がない）は、mod自体を調整して
 * 数えることができるようにする"). Each grows only over there, so a quest counting one never counts what was done at home
 * (the game's statistics do not know which world they were earned in).
 */
public final class ZwStats {
    public static final DeferredRegister<Identifier> STATS = DeferredRegister.create(Registries.CUSTOM_STAT, NookOfTheDead.MODID);

    /** Ticks spent in the If. */
    public static final Supplier<Identifier> TIME_IN_IF = stat("time_in_if");
    /** Nights seen through in the If, slept or awake: there at dusk and still there, alive, at dawn. */
    public static final Supplier<Identifier> IF_NIGHTS = stat("if_nights");
    /** The town's chests and barrels opened while they still held what was left in them (their loot rolled). */
    public static final Supplier<Identifier> IF_CONTAINERS_OPENED = stat("if_containers_opened");
    /** Diaries read: each one once, however many copies. */
    public static final Supplier<Identifier> DIARIES_READ = stat("diaries_read");
    /** Kinds of the If's ground walked into ({@link dev.nookofthedead.world.Places#region}). */
    public static final Supplier<Identifier> REGIONS_VISITED = stat("regions_visited");
    /** Bells rung that set five or more of the dead going to them. */
    public static final Supplier<Identifier> BELL_DRAWS = stat("bell_draws");
    /** The mutated turned back to plain zombies by a thrown suppressant. */
    public static final Supplier<Identifier> MUTATED_REVERTED = stat("mutated_reverted");
    /** Screamers killed before they screamed. */
    public static final Supplier<Identifier> SCREAMERS_SILENCED = stat("screamers_silenced");
    /** Suppressants taken out of a brewing stand that brewed them. */
    public static final Supplier<Identifier> SUPPRESSANTS_BREWED = stat("suppressants_brewed");
    /** Deaths in the If. */
    public static final Supplier<Identifier> IF_DEATHS = stat("if_deaths");

    private static Supplier<Identifier> stat(String name) {
        Identifier id = NookOfTheDead.id(name);
        STATS.register(name, () -> id);
        return () -> id;
    }

    /** Each one's formatter, once they are registered (the game's own do the same as they register theirs). */
    static void formatters() {
        Stats.CUSTOM.get(TIME_IN_IF.get(), StatFormatter.TIME);
        for (Supplier<Identifier> s : java.util.List.of(IF_NIGHTS, IF_CONTAINERS_OPENED, DIARIES_READ, REGIONS_VISITED, BELL_DRAWS,
                MUTATED_REVERTED, SCREAMERS_SILENCED, SUPPRESSANTS_BREWED, IF_DEATHS)) {
            Stats.CUSTOM.get(s.get(), StatFormatter.DEFAULT);
        }
    }

    /** One more of {@code stat} for {@code player}. */
    public static void add(ServerPlayer player, Supplier<Identifier> stat) {
        add(player, stat, 1);
    }

    public static void add(ServerPlayer player, Supplier<Identifier> stat, int count) {
        player.awardStat(stat.get(), count);
    }

    /** How many of {@code stat} {@code player} has. */
    public static int get(ServerPlayer player, Supplier<Identifier> stat) {
        return player.getStats().getValue(Stats.CUSTOM.get(stat.get()));
    }

    private ZwStats() {}
}
