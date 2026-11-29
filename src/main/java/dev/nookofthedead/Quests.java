package dev.nookofthedead;

import java.util.List;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;

import dev.nookofthedead.ending.Cure;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What the pack's quest book asks of the fallen world that the game cannot tell by itself (2026-11-29): the time spent
 * over there, the nights seen through, where one has been ({@link dev.nookofthedead.world.Places}), deaths over there.
 * Each is a statistic ({@link ZwStats}) or a quest advancement of no display ({@link ZwAdvancements#quest}).
 */
@EventBusSubscriber(modid = NookOfTheDead.MODID)
public final class Quests {
    /** How often a player over there is looked at, in ticks. */
    static final int EVERY = 20;

    /**
     * A night being seen through over there: the day it fell on ({@code day}, of the level's day time), whether it has all
     * been spent awake in a safe corner so far ({@code safe}). Not kept past a logout: a night is seen through in one go.
     */
    public record Night(long day, boolean safe) {
        static final Night NONE = new Night(-1, false);
    }

    public static final Supplier<AttachmentType<Night>> NIGHT = dev.nookofthedead.infection.Infection.ATTACHMENT_TYPES.register("night",
            () -> AttachmentType.builder(() -> Night.NONE).build());

    /**
     * Whether a player's deaths over there have been counted from their first step in ({@link #DEATHS_KNOWN}): those who
     * were there before the count began (1.2.5) cannot be told never to have died, so Alive to Tell It is not theirs.
     */
    public static final Supplier<AttachmentType<Boolean>> DEATHS_KNOWN = dev.nookofthedead.infection.Infection.ATTACHMENT_TYPES.register(
            "deaths_known", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("known"), known -> known).copyOnDeath().build());

    // the places' (dev.nookofthedead.world.Places): registered here, where they are made as the mod starts
    /** The kinds of ground a player has walked into ({@link dev.nookofthedead.world.Places#region}), by name: kept through death. */
    public static final Supplier<AttachmentType<List<String>>> REGIONS = dev.nookofthedead.infection.Infection.ATTACHMENT_TYPES.register(
            "regions_visited", () -> AttachmentType.<List<String>>builder(() -> List.of())
                    .serialize(Codec.STRING.listOf().fieldOf("regions"), r -> !r.isEmpty()).copyOnDeath().build());

    /** Whether a player has stood on the laboratory's roof since logging in. */
    public static final Supplier<AttachmentType<Boolean>> ON_LAB_ROOF = dev.nookofthedead.infection.Infection.ATTACHMENT_TYPES.register(
            "on_lab_roof", () -> AttachmentType.builder(() -> false).build());

    /** Dusk, of the day's 24000 ticks: from here a night is being seen through. */
    static final long DUSK = 12000;
    /** Past this, too late to have been there at dusk. */
    static final long DUSK_END = 13800;

    /** Called as a player first steps in (as the tab's root is given): from now on their deaths over there are counted. */
    public static void firstIn(ServerPlayer player) {
        if (!ZwAdvancements.has(player, "root")) {
            player.setData(DEATHS_KNOWN, true);
        }
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || player.tickCount % EVERY != 0) {
            return;
        }
        ServerLevel level = player.level();
        if (!NookOfTheDead.fallen(level)) {
            if (player.getData(NIGHT).day() >= 0) {
                player.setData(NIGHT, Night.NONE);
            }
            return;
        }
        if (!player.isAlive()) {
            return;
        }
        ZwStats.add(player, ZwStats.TIME_IN_IF, EVERY);
        night(player, level);
        dev.nookofthedead.world.Places.look(player, level);
        pearls(player, level);
        if (player.tickCount % 100 == 0 && !ZwAdvancements.has(player, "quest/mirror_walled")) {
            BlockPos mirror = dev.nookworks.ifworld.IfWorld.get(level.getServer()).ifMirror();
            if (mirror != null && mirror.distSqr(player.blockPosition()) <= 16 * 16 && level.isLoaded(mirror) && walledIn(level, mirror)) {
                ZwAdvancements.quest(player, "mirror_walled");
            }
        }
    }

    /** How many open places round the way home {@link #walledIn} looks through before calling it open. */
    static final int ROOM = 400;

    /**
     * Whether the mirror at {@code mirror} (its lower half) stands walled in: from the places beside it, through what is
     * open or what the dead break (soft or fragile), nowhere further than {@link #ROOM} places away - nor up to the sky -
     * can be reached. A room round it of stone or iron, its door one they do not break.
     */
    public static boolean walledIn(ServerLevel level, BlockPos mirror) {
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> open = new java.util.ArrayDeque<>();
        seen.add(mirror);
        seen.add(mirror.above());
        for (BlockPos half : new BlockPos[] {mirror, mirror.above()}) {
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                BlockPos next = half.relative(d);
                if (seen.add(next) && through(level, next)) {
                    open.add(next);
                }
            }
        }
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            if (seen.size() > ROOM || at.getY() >= level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ())) {
                return false;
            }
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                BlockPos next = at.relative(d);
                if (seen.add(next) && through(level, next)) {
                    open.add(next);
                }
            }
        }
        return true;
    }

    /** Whether the dead get through {@code at}: open, or a block of the kind they break. */
    private static boolean through(ServerLevel level, BlockPos at) {
        net.minecraft.world.level.block.state.BlockState state = level.getBlockState(at);
        return !state.isCollisionShapeFullBlock(level, at) || state.is(dev.nookofthedead.registry.ZwTags.SOFT)
                || state.is(dev.nookofthedead.registry.ZwTags.FRAGILE);
    }

    /**
     * The Lode Pearls a player keeps: one bound to a lodestone at home, carried over there (the way home ready); one bound
     * to a relay's lodestone up the tower, in the Ender Chest (the way back up after a death).
     */
    static void pearls(ServerPlayer player, ServerLevel level) {
        if (!ZwAdvancements.has(player, "quest/home_pearl_ready")) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                if (bound(player.getInventory().getItem(i)).map(to -> to.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)).orElse(false)) {
                    ZwAdvancements.quest(player, "home_pearl_ready");
                    break;
                }
            }
        }
        if (!ZwAdvancements.has(player, "quest/waypoint_pearl_stored")) {
            dev.nookofthedead.world.Ascent.Site site = dev.nookofthedead.world.Ascent.site(level.getSeed());
            java.util.Set<BlockPos> relays = java.util.Set.of(dev.nookofthedead.world.Tower.lodestone(site, dev.nookofthedead.world.Tower.R1),
                    dev.nookofthedead.world.Tower.lodestone(site, dev.nookofthedead.world.Tower.R2),
                    dev.nookofthedead.world.Tower.lodestone(site, dev.nookofthedead.world.Tower.R3));
            var chest = player.getEnderChestInventory();
            for (int i = 0; i < chest.getContainerSize(); i++) {
                if (bound(chest.getItem(i)).map(to -> to.dimension().equals(level.dimension()) && relays.contains(to.pos())).orElse(false)) {
                    ZwAdvancements.quest(player, "waypoint_pearl_stored");
                    break;
                }
            }
        }
    }

    /** Where a Lode Pearl is bound to, if {@code stack} is one. */
    static java.util.Optional<net.minecraft.core.GlobalPos> bound(ItemStack stack) {
        return stack.is(dev.nookworks.registry.ModItems.LODE_PEARL.get()) ? dev.nookworks.pearl.LodePearlItem.lodestone(stack) : java.util.Optional.empty();
    }

    /** Whether a player's way home was smashed while they were over there, and no mirror set down since. */
    public static final Supplier<AttachmentType<Boolean>> MIRROR_LOST = dev.nookofthedead.infection.Infection.ATTACHMENT_TYPES.register(
            "mirror_lost", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("lost"), lost -> lost).build());

    /** A mirror set down over there after the way home was smashed: a new way home. */
    @SubscribeEvent
    static void onPlace(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getLevel() instanceof ServerLevel level && NookOfTheDead.fallen(level)
                && event.getPlacedBlock().is(dev.nookworks.registry.ModTravel.IF_MIRROR.get()) && player.getData(MIRROR_LOST)) {
            player.setData(MIRROR_LOST, false);
            ZwAdvancements.quest(player, "new_way_home");
        }
    }

    /** Home through the mirror with under three minutes left: the swimming head heeded. */
    @SubscribeEvent
    static void onChangedDimension(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getFrom().equals(dev.nookworks.ifworld.IfWorld.KEY)
                && event.getTo().equals(net.minecraft.world.level.Level.OVERWORLD) && player.isAlive()
                && dev.nookofthedead.infection.Infection.infected(player)
                && dev.nookofthedead.infection.Infection.left(player) <= dev.nookofthedead.infection.Infection.SYMPTOMS) {
            ZwAdvancements.quest(player, "home_in_time");
        }
    }

    /**
     * A chest or barrel over there opened while it still holds what was left in it (its loot not yet rolled): searched.
     * The far note read off its lectern.
     */
    @SubscribeEvent
    static void onUseBlock(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND
                || !NookOfTheDead.fallen(player.level()) || player.isSecondaryUseActive() && !event.getItemStack().isEmpty()) {
            return;
        }
        var be = player.level().getBlockEntity(event.getPos());
        if (be instanceof net.minecraft.world.RandomizableContainer container && container.getLootTable() != null) {
            ZwStats.add(player, ZwStats.IF_CONTAINERS_OPENED);
        }
        if (be instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern && lectern.hasBook() && farNote(lectern.getBook())) {
            ZwAdvancements.quest(player, "far_note");
        }
    }

    /** The far note read in hand. */
    @SubscribeEvent
    static void onUseItem(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player && farNote(event.getItemStack())) {
            ZwAdvancements.quest(player, "far_note");
        }
    }

    /** Whether {@code stack} is the refuge's note, left in its back room ({@link dev.nookofthedead.world.Refuge#note}). */
    static boolean farNote(ItemStack stack) {
        net.minecraft.network.chat.Component name = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        return stack.is(net.minecraft.world.item.Items.WRITTEN_BOOK) && name != null
                && name.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && t.getKey().equals("item.nookofthedead.refuge_note");
    }

    /** A trap's wire in the galleries cut with shears, so it never fires. */
    @SubscribeEvent
    static void onBreak(net.neoforged.neoforge.event.level.block.BreakBlockEvent event) {
        net.minecraft.world.level.block.state.BlockState state = event.getState();
        if (event.getPlayer() instanceof ServerPlayer player && event.getLevel() instanceof ServerLevel level && NookOfTheDead.fallen(level)
                && state.is(net.minecraft.world.level.block.Blocks.TRIPWIRE) && !state.getValue(net.minecraft.world.level.block.TripWireBlock.POWERED)
                && player.getMainHandItem().canPerformAction(net.neoforged.neoforge.common.ItemAbilities.SHEARS_DISARM)
                && Math.abs(event.getPos().getY() - dev.nookofthedead.world.Tunnels.FLOOR) <= 1) {
            for (BlockPos at : BlockPos.betweenClosed(event.getPos().offset(-4, -1, -4), event.getPos().offset(4, 2, 4))) {
                if (level.getBlockState(at).is(net.minecraft.world.level.block.Blocks.DISPENSER)) {
                    ZwAdvancements.quest(player, "trap_disarmed");
                    return;
                }
            }
        }
    }

    /** One of them killed by a player: a screamer that had not screamed yet, silenced; one in the elite's gear, the armoured dead. */
    @SubscribeEvent
    static void onKilled(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer killer) || !NookOfTheDead.fallen(killer.level())) {
            return;
        }
        var dead = event.getEntity();
        if (dead instanceof dev.nookofthedead.entity.MutatedZombie zombie && zombie.screamer()
                && !dead.entityTags().contains(dev.nookofthedead.entity.Mind.SCREAMED)) {
            ZwStats.add(killer, ZwStats.SCREAMERS_SILENCED);
        }
        if (dead.entityTags().contains(dev.nookofthedead.entity.MutatedZombie.ELITE)) {
            ZwAdvancements.quest(killer, "armored_dead");
        }
    }

    /** A zombie villager once mutated, cured: brought back, for everyone near who saw it. */
    @SubscribeEvent
    static void onConverted(net.neoforged.neoforge.event.entity.living.LivingConversionEvent.Post event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.monster.zombie.ZombieVillager was
                && was.entityTags().contains(dev.nookofthedead.infection.SuppressantEffect.WAS_MUTATED)
                && event.getOutcome() instanceof net.minecraft.world.entity.npc.villager.Villager && was.level() instanceof ServerLevel level) {
            for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, was.getBoundingBox().inflate(16))) {
                ZwAdvancements.quest(player, "brought_back");
            }
        }
    }

    /**
     * The night: there at dusk, and still there, alive, when the day it fell on is over - slept through or not. Spent
     * awake in a Dark Matter's reach all the while, it was held out; over a cured If, it was the first quiet one.
     */
    public static void night(ServerPlayer player, ServerLevel level) {
        long time = level.getDefaultClockTime();
        long day = Math.floorDiv(time, 24000L);
        long of = Math.floorMod(time, 24000L);
        Night night = player.getData(NIGHT);
        if (night.day() >= 0 && day > night.day()) {
            ZwStats.add(player, ZwStats.IF_NIGHTS);
            if (night.safe()) {
                ZwAdvancements.quest(player, "holdout");
            }
            if (Cure.cured(level)) {
                ZwAdvancements.quest(player, "night_after_cure");
            }
            night = Night.NONE;
            player.setData(NIGHT, night);
        }
        if (night.day() < 0 && of >= DUSK && of < DUSK_END) {
            night = new Night(day, true);
            player.setData(NIGHT, night);
        }
        if (night.day() >= 0 && night.safe() && (player.isSleeping()
                || !dev.nookofthedead.world.Sanctuary.near(level, player.blockPosition()))) {
            player.setData(NIGHT, new Night(night.day(), false));
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.setData(NIGHT, Night.NONE);
            if (NookOfTheDead.fallen(player.level())) {
                ZwStats.add(player, ZwStats.IF_DEATHS);
            }
        }
    }

    /** Alive to Tell It, as the vaccine goes out: never dead over there, counted from the first step in. */
    public static void cured(ServerPlayer player) {
        ZwAdvancements.award(player, "cure");
        if (player.getData(DEATHS_KNOWN) && ZwStats.get(player, ZwStats.IF_DEATHS) == 0) {
            ZwAdvancements.award(player, "deathless");
        }
    }

    private Quests() {}
}
