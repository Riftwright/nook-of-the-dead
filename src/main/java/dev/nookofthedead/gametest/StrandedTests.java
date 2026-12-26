package dev.nookofthedead.gametest;

import static dev.nookofthedead.gametest.ZwGameTests.check;
import static dev.nookofthedead.gametest.ZwGameTests.leave;
import static dev.nookofthedead.gametest.ZwGameTests.player;
import static dev.nookofthedead.gametest.ZwGameTests.test;

import java.util.List;
import java.util.Set;

import dev.nookofthedead.Stranded;
import dev.nookofthedead.entity.Hardness;
import dev.nookofthedead.registry.ZwEffects;
import dev.nookofthedead.world.Desert;
import dev.nookofthedead.world.District;
import dev.nookofthedead.world.Rooftops;
import dev.nookofthedead.world.Town;
import dev.nookofthedead.world.Traces;
import dev.nookworks.ifworld.IfGates;
import dev.nookworks.ifworld.IfLevel;
import dev.nookworks.ifworld.IfWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;

/**
 * Stranded in the If (2026-11-30): the dead growing with the days, the way out shut until the vaccine, death keeping one
 * there, the things to start with and the roof camp to start on.
 */
final class StrandedTests {
    static void register() {
        // about Easy for three days, Normal by the sixth, Hard by the tenth, and on past it, a little, to a limit
        test("stranded_the_dead_grow_with_the_days", helper -> {
            check(helper, Stranded.at(0).equals(Hardness.EASY) && Stranded.at(2.9).equals(Hardness.EASY), "Easy for the first three days");
            check(helper, Stranded.at(6).equals(Hardness.NORMAL), "Normal on the sixth: " + Stranded.at(6));
            check(helper, Stranded.at(10).equals(Hardness.HARD), "Hard on the tenth: " + Stranded.at(10));
            double last = 0;
            for (double day = 0; day <= 60; day += 0.5) {
                double crowd = Stranded.at(day).crowd();
                check(helper, crowd >= last - 1e-9, "never fewer as the days go: day " + day + " " + crowd + " < " + last);
                last = crowd;
            }
            check(helper, Stranded.at(30).crowd() > Hardness.HARD.crowd(), "past Hard by the thirtieth");
            check(helper, Math.abs(Stranded.at(60).crowd() - Hardness.HARD.crowd() * 1.6) < 1e-9 && Stranded.at(90).equals(Stranded.at(60)),
                    "no further than three-fifths past Hard: " + Stranded.at(60).crowd());
            check(helper, !Stranded.at(7).smellsBlood() && Stranded.at(9).smellsBlood(), "a room no shelter from halfway to Hard");
            helper.succeed();
        });

        // the dead grow with the days only where the world chose a pace; with none, the game's difficulty holds
        test("if_stranded_no_pace_keeps_the_difficulty", helper -> {
            ServerLevel ifLevel = open(helper.getLevel().getServer());
            long now = ifLevel.getDefaultClockTime();
            try {
                Stranded.trying(Stranded.Kit.CHEST, Stranded.Pace.NONE, BlockPos.ZERO, now - 24000L * 20);
                check(helper, Stranded.hardness(ifLevel) == null, "no pace: twenty days in, still the game's own difficulty");
                Stranded.trying(Stranded.Kit.CHEST, Stranded.Pace.NORMAL, BlockPos.ZERO, now - 24000L * 20);
                Hardness grown = Stranded.hardness(ifLevel);
                check(helper, ifLevel.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL || grown != null && grown.crowd() > Hardness.HARD.crowd(),
                        "a pace: twenty days in, past Hard: " + grown);
            } finally {
                Stranded.doneTrying(helper.getLevel().getServer());
            }
            helper.succeed();
        });

        // the bare things: three suppressants, a worn sword, bread and torches (the gun only with Nook Arms there)
        test("stranded_things_to_start_with", helper -> {
            List<ItemStack> things = Stranded.things();
            long doses = things.stream().filter(ZwEffects::isSuppressant).count();
            check(helper, doses == 3, "three suppressants: " + doses);
            ItemStack sword = things.stream().filter(s -> s.is(Items.IRON_SWORD)).findFirst().orElse(ItemStack.EMPTY);
            check(helper, !sword.isEmpty() && sword.getOrDefault(DataComponents.DAMAGE, 0) > 0, "a worn sword");
            check(helper, things.stream().anyMatch(s -> s.is(Items.BREAD)) && things.stream().anyMatch(s -> s.is(Items.TORCH)), "bread and torches");
            boolean arms = net.neoforged.fml.ModList.get().isLoaded("nookarms");
            boolean gun = things.stream().anyMatch(s -> s.getItem().builtInRegistryHolder().key().identifier().getNamespace().equals("nookarms"));
            check(helper, gun == arms, "a gun exactly when Nook Arms is there: " + gun);
            helper.succeed();
        });

        // shut: nothing out of the If, by any way, in survival; creative passes; out of the mode, nothing is shut by it
        test("if_stranded_no_way_out_until_the_vaccine", 200, helper -> {
            MinecraftServer server = helper.getLevel().getServer();
            ServerLevel ifLevel = open(server);
            ifLevel.getChunk(0, 0);
            BlockPos at = new BlockPos(8, ifLevel.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 8, 8), 8);
            ServerPlayer player = player(helper, GameType.SURVIVAL);
            try {
                IfGates.passing(() -> player.teleportTo(ifLevel, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.<Relative>of(), 0, 0, true));
                check(helper, player.level() == ifLevel, "in the If to begin");
                check(helper, !leaving(player), "out of the mode, the mirror's way home is not ours to shut");
                Stranded.trying(Stranded.Kit.NONE, Stranded.Pace.NORMAL, at, ifLevel.getDefaultClockTime());
                try {
                    check(helper, Stranded.locked(server) == !dev.nookofthedead.ending.Cure.released(server), "shut until the vaccine is out");
                    if (Stranded.locked(server)) {
                        check(helper, leaving(player), "stranded, even the mirror's own trip home is refused");
                        player.setGameMode(GameType.CREATIVE);
                        check(helper, !leaving(player), "in creative it passes");
                        player.setGameMode(GameType.SURVIVAL);
                        TeleportTransition respawn = Stranded.respawn(player);
                        check(helper, respawn != null && respawn.newLevel() == ifLevel && BlockPos.containing(respawn.position()).equals(at),
                                "a death with no bed there wakes at the start, in the If: " + (respawn == null ? null : respawn.position()));
                    }
                } finally {
                    Stranded.doneTrying(server);
                }
            } finally {
                leave(helper, player);
            }
            helper.succeed();
        });

        // no mirror home at the start; once the vaccine is out, one is set down on the start's roof
        test("if_stranded_way_home_comes_with_the_vaccine", 200, helper -> {
            ServerLevel ifLevel = open(helper.getLevel().getServer());
            ifLevel.getChunk(40 >> 4, 40 >> 4);                      // its heights read below: made first (they read as the bottom else)
            BlockPos start = new BlockPos(40, ifLevel.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 40, 40) + 1, 40);
            if (dev.nookworks.ifworld.IfMirrors.standing(ifLevel) == null) {
                Stranded.wayHome(ifLevel, start);
                BlockPos mirror = dev.nookworks.ifworld.IfMirrors.standing(ifLevel);
                check(helper, mirror != null && Math.abs(mirror.getX() - start.getX()) + Math.abs(mirror.getZ() - start.getZ()) <= 16, "the way home set down by the start " + start + ": " + mirror);
                dev.nookworks.ifworld.IfMirrors.removed(ifLevel, mirror);
                ifLevel.setBlockAndUpdate(mirror.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                ifLevel.setBlockAndUpdate(mirror, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
            helper.succeed();
        });

        // the vaccine out, the mode itself sets the way home down, once: a mirror taken away since is not set down again
        test("if_stranded_way_home_seen_to_once", 400, helper -> {
            MinecraftServer server = helper.getLevel().getServer();
            ServerLevel ifLevel = open(server);
            ifLevel.getChunk(72 >> 4, 72 >> 4);
            BlockPos start = new BlockPos(72, ifLevel.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 72, 72) + 1, 72);
            check(helper, dev.nookworks.ifworld.IfMirrors.standing(ifLevel) == null, "none stands before");
            ServerPlayer player = player(helper, GameType.CREATIVE);
            try {
                Stranded.trying(Stranded.Kit.NONE, Stranded.Pace.NONE, start, ifLevel.getDefaultClockTime());
                second(player);
                check(helper, dev.nookworks.ifworld.IfMirrors.standing(ifLevel) == null, "none while it is shut");
                dev.nookofthedead.ending.Cure.cure(server);
                second(player);
                BlockPos mirror = dev.nookworks.ifworld.IfMirrors.standing(ifLevel);
                check(helper, mirror != null && Math.abs(mirror.getX() - start.getX()) + Math.abs(mirror.getZ() - start.getZ()) <= 16,
                        "set down by the start " + start + ": " + mirror);
                dev.nookworks.ifworld.IfMirrors.removed(ifLevel, mirror);
                ifLevel.setBlockAndUpdate(mirror.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                ifLevel.setBlockAndUpdate(mirror, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                second(player);
                check(helper, dev.nookworks.ifworld.IfMirrors.standing(ifLevel) == null, "taken away, and not set down again");
            } finally {
                dev.nookofthedead.ending.Cure.forget(server);
                Stranded.doneTrying(server);
                leave(helper, player);
            }
            helper.succeed();
        });

        // where everyone starts: a roof camp standing whole, its cold fire by it
        test("if_stranded_starts_on_a_roof_camp", 1200, helper -> {
            ServerLevel ifLevel = open(helper.getLevel().getServer());
            BlockPos camp = Rooftops.startCamp(ifLevel, 0, 0, 6);
            check(helper, camp != null, "a roof camp near the If's middle");
            double rise = camp.getY() - dev.nookofthedead.world.Town.streetHeight(ifLevel.getSeed(), camp.getX(), camp.getZ());
            check(helper, rise >= Rooftops.START_HEIGHT, "high over the street: " + rise + " at " + camp.toShortString());
            boolean fire = false;
            for (BlockPos near : BlockPos.betweenClosed(camp.offset(-2, -1, -2), camp.offset(2, 1, 2))) {
                fire |= ifLevel.getBlockState(near).is(net.minecraft.world.level.block.Blocks.CAMPFIRE);
            }
            check(helper, fire, "its fire by the start at " + camp.toShortString());
            check(helper, Rooftops.free(ifLevel, camp), "room to stand at the start " + camp.toShortString() + ": " + ifLevel.getBlockState(camp) + ", over it "
                    + ifLevel.getBlockState(camp.above()));
            helper.succeed();
        });

        // the kit's chest goes in a free cell of the camp's floor, whichever of the eight ways a camp one may start on lies: not where its
        // keeper sits (a body, no block: the chest was set down in it), nor up on its barrel (the night review, 2026-12-22;
        // the user: "空のますにおくように")
        test("if_stranded_chest_goes_in_a_free_cell", 1200, helper -> {
            ServerLevel ifLevel = open(helper.getLevel().getServer());
            long seed = ifLevel.getSeed();
            Set<String> ways = new java.util.HashSet<>();
            List<String> wrong = new java.util.ArrayList<>();
            for (int r = 0; r <= 16 && ways.size() < 8; r++) {
                for (int bx = -r; bx <= r; bx++) {
                    for (int bz = -r; bz <= r; bz++) {
                        if (Math.max(Math.abs(bx), Math.abs(bz)) != r) {
                            continue;
                        }
                        for (Town.Lot lot : Town.lots(seed, bx, bz)) {
                            BlockPos camp = Rooftops.where(ifLevel, lot);
                            if (camp == null || Desert.on(seed, lot) || Traces.fall(lot, District.of(seed, bx, bz)) != null
                                    || camp.getY() - Town.streetHeight(seed, camp.getX(), camp.getZ()) < Rooftops.START_HEIGHT) {
                                continue;
                            }
                            BlockPos keeper = Rooftops.cell(ifLevel, lot, 2, 1);
                            BlockPos barrel = Rooftops.cell(ifLevel, lot, 2, 0);
                            String way = keeper.subtract(camp).toShortString() + " / " + barrel.subtract(camp).toShortString();
                            if (ways.contains(way) || Rooftops.standing(ifLevel, lot) == null || !Rooftops.free(ifLevel, camp)) {
                                continue;
                            }
                            ways.add(way);
                            BlockPos at = Stranded.chestSpot(ifLevel, camp);
                            if (at == null || at.equals(keeper) || at.getY() != camp.getY() || !ifLevel.getBlockState(at).isAir()
                                    || ifLevel.getBlockEntity(at.below()) != null) {
                                wrong.add("[keeper / barrel " + way + "] chest " + (at == null ? "none" : at.subtract(camp).toShortString()));
                            }
                        }
                    }
                }
            }
            check(helper, ways.size() >= 6, "camps lying most ways: " + ways);
            check(helper, wrong.isEmpty(), wrong.size() + " of " + ways.size() + " ways wrong: " + wrong);
            helper.succeed();
        });

        // told as the dead grow, and no more once they have stopped growing (the review, 2026-12-26: each fifth day for good)
        test("stranded_told_only_while_they_grow", helper -> {
            check(helper, Stranded.stage(2.9) == 0 && Stranded.stage(3) == 1 && Stranded.stage(6) == 2 && Stranded.stage(10) == 3, "the first three");
            check(helper, Stranded.stage(29.9) == 6 && Stranded.stage(30) == 7, "to the thirtieth: " + Stranded.stage(29.9) + ", " + Stranded.stage(30));
            check(helper, Stranded.stage(35) == 7 && Stranded.stage(400) == 7, "none after: " + Stranded.stage(35) + ", " + Stranded.stage(400));
            helper.succeed();
        });

        // the start's roof broken, built over, on fire or under water since: one is set down beside it, where one can stand
        // (the review, 2026-12-26: always at the start itself, to fall or choke there death after death)
        test("stranded_start_broken_up_sets_one_down_beside_it", helper -> {
            ServerLevel level = helper.getLevel();
            BlockPos cell = new BlockPos(3, 1, 3);
            BlockPos start = helper.absolutePos(cell);
            check(helper, Stranded.footing(level, start).equals(start), "whole: the start itself");
            helper.setBlock(cell.below(), net.minecraft.world.level.block.Blocks.AIR);
            beside(helper, start, "its floor gone");
            helper.setBlock(cell.east(), net.minecraft.world.level.block.Blocks.BARREL);
            check(helper, Stranded.footing(level, start).getY() == start.getY(), "on the roof itself, not on the barrel by the hole: "
                    + Stranded.footing(level, start).subtract(start).toShortString());
            helper.setBlock(cell.east(), net.minecraft.world.level.block.Blocks.AIR);
            helper.setBlock(cell.below(), net.minecraft.world.level.block.Blocks.MAGMA_BLOCK);
            beside(helper, start, "its floor burning");
            helper.setBlock(cell.below(), net.minecraft.world.level.block.Blocks.STONE);
            helper.setBlock(cell.above(), net.minecraft.world.level.block.Blocks.STONE);
            beside(helper, start, "walled in at the head");
            helper.setBlock(cell.above(), net.minecraft.world.level.block.Blocks.AIR);
            helper.setBlock(cell, net.minecraft.world.level.block.Blocks.FIRE);
            beside(helper, start, "on fire");
            helper.setBlock(cell, net.minecraft.world.level.block.Blocks.AIR);
            check(helper, Stranded.footing(level, start).equals(start), "mended: the start again");
            for (int x = 0; x < 7; x++) {
                for (int z = 0; z < 7; z++) {
                    helper.setBlock(new BlockPos(x, 0, z), net.minecraft.world.level.block.Blocks.AIR);
                }
            }
            beside(helper, start, "the whole roof gone");
            helper.succeed();
        });

        // an operator's reset waiting for the next start: nobody is brought into the If, by a login or a death, and whoever is in it may
        // go (the review, 2026-12-26: they were held in it, and those out of it brought back). Asked and undone within the step
        test("if_stranded_nobody_let_in_while_a_reset_waits", 200, helper -> {
            MinecraftServer server = helper.getLevel().getServer();
            ServerLevel ifLevel = open(server);
            ifLevel.getChunk(0, 0);
            BlockPos at = new BlockPos(8, ifLevel.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 8, 8) + 1, 8);
            ServerPlayer out = player(helper, GameType.SURVIVAL);
            ServerPlayer in = player(helper, GameType.SURVIVAL);
            try {
                IfGates.passing(() -> in.teleportTo(ifLevel, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.<Relative>of(), 0, 0, true));
                Stranded.trying(Stranded.Kit.CHEST, Stranded.Pace.NORMAL, at, ifLevel.getDefaultClockTime());
                IfWorld.get(server).requestReset();
                check(helper, Stranded.locked(server), "shut all the same");
                check(helper, !leaving(in), "whoever is in it may go");
                check(helper, Stranded.respawn(in) == null, "a death does not take one to the start");
                Stranded.bring(out);
                check(helper, out.level() == helper.getLevel(), "nobody brought in");
                check(helper, !out.getData(Stranded.BROUGHT) && out.getInventory().isEmpty(), "nor taken for one who was, nor given their things");
                second(out);
                check(helper, out.level() == helper.getLevel(), "nor a second later");
                second(in);
                check(helper, !in.level().dimension().equals(IfWorld.KEY), "whoever was in it sent home, a second later");
                IfWorld.get(server).forgetReset();
                Stranded.bring(out);
                check(helper, out.level() == ifLevel && out.getData(Stranded.BROUGHT) && !out.getInventory().isEmpty(), "no reset: brought in, with their things");
            } finally {
                IfWorld.get(server).forgetReset();
                Stranded.doneTrying(server);
                leave(helper, out);
                leave(helper, in);
            }
            helper.succeed();
        });

        // the trip in refused (another mod's say): not taken for brought in, and given nothing, till one gets there
        test("if_stranded_nothing_given_till_one_is_there", 200, helper -> {
            MinecraftServer server = helper.getLevel().getServer();
            ServerLevel ifLevel = open(server);
            ifLevel.getChunk(0, 0);
            BlockPos at = new BlockPos(8, ifLevel.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 8, 8) + 1, 8);
            ServerPlayer player = player(helper, GameType.SURVIVAL);
            java.util.function.Consumer<EntityTravelToDimensionEvent> no = event -> event.setCanceled(event.isCanceled() || event.getEntity() == player);
            NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.NORMAL, false, EntityTravelToDimensionEvent.class, no);
            try {
                Stranded.trying(Stranded.Kit.CHEST, Stranded.Pace.NORMAL, at, ifLevel.getDefaultClockTime());
                Stranded.bring(player);
                check(helper, player.level() == helper.getLevel(), "the trip refused");
                check(helper, !player.getData(Stranded.BROUGHT) && player.getInventory().isEmpty(), "nothing given where they are");
                NeoForge.EVENT_BUS.unregister(no);
                Stranded.bring(player);
                int breads = player.getInventory().countItem(Items.BREAD);
                check(helper, player.level() == ifLevel && player.getData(Stranded.BROUGHT) && breads == 8, "then there, with their things: " + breads);
                Stranded.bring(player);
                check(helper, player.getInventory().countItem(Items.BREAD) == 8, "once: " + player.getInventory().countItem(Items.BREAD));
            } finally {
                NeoForge.EVENT_BUS.unregister(no);
                Stranded.doneTrying(server);
                leave(helper, player);
            }
            helper.succeed();
        });

        // a new If, whatever its number: what was kept of the old one is forgotten, the mode's start with it (the review, 2026-12-26)
        test("if_reset_forgets_the_old_if", 200, helper -> {
            MinecraftServer server = helper.getLevel().getServer();
            ServerLevel ifLevel = open(server);
            check(helper, !dev.nookofthedead.IfAge.look(server), "the same If: nothing to forget");
            Stranded stranded = Stranded.trying(Stranded.Kit.CHEST, Stranded.Pace.NORMAL, new BlockPos(8, 90, 8), ifLevel.getDefaultClockTime());
            try {
                dev.nookofthedead.ending.Cure.cure(server);
                dev.nookofthedead.ending.LostKeys.lost(server, 2);
                check(helper, !dev.nookofthedead.IfAge.look(server) && dev.nookofthedead.ending.Cure.released(server)
                        && dev.nookofthedead.ending.LostKeys.waiting(server) >= 2 && stranded.start() != null, "all kept while it is the same");
                dev.nookofthedead.IfAge.note(server, IfWorld.get(server).generation() - 1);
                check(helper, dev.nookofthedead.IfAge.look(server), "another If");
                check(helper, !dev.nookofthedead.ending.Cure.released(server), "not cured, though its number is the same");
                check(helper, dev.nookofthedead.ending.LostKeys.waiting(server) == 0, "no key lost in it: " + dev.nookofthedead.ending.LostKeys.waiting(server));
                check(helper, stranded.start() == null && Stranded.locked(server), "no start in it yet, and shut");
                check(helper, !dev.nookofthedead.IfAge.look(server), "once");
            } finally {
                dev.nookofthedead.ending.Cure.forget(server);
                Stranded.doneTrying(server);
            }
            helper.succeed();
        });
    }

    /** One brought to {@code start} is set down somewhere else that one can stand. */
    private static void beside(net.minecraft.gametest.framework.GameTestHelper helper, BlockPos start, String why) {
        ServerLevel level = helper.getLevel();
        BlockPos at = Stranded.footing(level, start);
        check(helper, !at.equals(start), why + ": not the start itself");
        check(helper, Rooftops.free(level, at) && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP),
                why + ": where one can stand, not at " + at.subtract(start).toShortString() + " from it, on " + level.getBlockState(at.below()));
    }

    /** The mode's once a second for {@code player}: a mock player has no ticks of its own. */
    private static void second(ServerPlayer player) {
        player.tickCount = 20;
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
    }

    /** Whether a trip home from the If, by the mirror (which Nookworks lets cross), would be refused. */
    private static boolean leaving(ServerPlayer player) {
        EntityTravelToDimensionEvent event = new EntityTravelToDimensionEvent(player, Level.OVERWORLD);
        IfGates.passing(() -> NeoForge.EVENT_BUS.post(event));
        return event.isCanceled();
    }

    private static ServerLevel open(MinecraftServer server) {
        IfWorld world = IfWorld.get(server);
        while (!world.rolled()) {
            world.addThrow(1 + server.overworld().getRandom().nextInt(6));
        }
        return IfLevel.open(server);
    }

    private StrandedTests() {}
}
