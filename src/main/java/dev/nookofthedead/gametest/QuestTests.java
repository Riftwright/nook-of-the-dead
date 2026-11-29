package dev.nookofthedead.gametest;

import static dev.nookofthedead.gametest.ZwGameTests.check;
import static dev.nookofthedead.gametest.ZwGameTests.leave;
import static dev.nookofthedead.gametest.ZwGameTests.player;
import static dev.nookofthedead.gametest.ZwGameTests.plain;
import static dev.nookofthedead.gametest.ZwGameTests.test;

import java.util.List;

import dev.nookofthedead.NookOfTheDead;
import dev.nookofthedead.Quests;
import dev.nookofthedead.ZwAdvancements;
import dev.nookofthedead.ZwStats;
import dev.nookofthedead.entity.Grenade;
import dev.nookofthedead.entity.MutatedZombie;
import dev.nookofthedead.registry.ZwEntities;
import dev.nookofthedead.registry.ZwItems;
import dev.nookofthedead.world.Diaries;
import dev.nookofthedead.world.Places;
import dev.nookofthedead.world.Tunnels;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * The fallen world's advancements and what the pack's quest book counts (2026-11-29): the tab rebuilt from nothing, the
 * statistics and the quest advancements of no display, and the ways the mod tells them.
 */
final class QuestTests {
    /** The tab: its root and sixteen. */
    static final List<String> TAB = List.of("root", "first_dose", "close_call", "till_morning", "glass_breaks", "first_kill", "familiar_face",
            "put_down", "bestiary", "institute_map", "vandal", "brewed", "far_institute", "sky_base", "cure", "deathless", "castle_top");

    /** Every quest advancement the mod gives. */
    static final List<String> QUESTS = List.of("place_rooftop_camp", "place_market", "place_white_church", "place_compound", "place_mine",
            "place_hideout", "place_shelter", "place_sewer", "place_zombie_village", "place_desert_town", "place_small_sea", "place_peak",
            "place_capital", "mirror_walled", "new_way_home", "holdout", "home_in_time", "lost_them_up_high", "decoy", "grenade_crowd",
            "armored_dead", "brought_back", "trap_disarmed", "map_marked", "sealed_room", "sealed_room_closed", "line_running",
            "line_fifth_lane", "home_pearl_ready", "far_note", "waypoint_1", "waypoint_2", "waypoint_3", "waypoint_pearl_stored",
            "lab_from_roof", "night_after_cure", "capital_diary");

    static void register() {
        // the tab as rebuilt, and nothing else in it: the quest ones show nowhere, the game's Zombie Doctor not copied
        test("quest_advancements_are_as_planned", helper -> {
            var advancements = helper.getLevel().getServer().getAdvancements();
            for (String name : TAB) {
                AdvancementHolder a = advancements.get(NookOfTheDead.id(name));
                check(helper, a != null && a.value().display().isPresent(), "the tab's " + name);
            }
            check(helper, advancements.get(NookOfTheDead.id("cured")) == null, "Back to Their Senses is gone (the game's Zombie Doctor)");
            for (String name : QUESTS) {
                AdvancementHolder a = advancements.get(NookOfTheDead.id("quest/" + name));
                check(helper, a != null && a.value().display().isEmpty(), "quest/" + name + ", of no display");
            }
            long shown = advancements.getAllAdvancements().stream().filter(a -> a.id().getNamespace().equals(NookOfTheDead.MODID)
                    && !a.id().getPath().startsWith("recipes/") && a.value().display().isPresent()).count();
            check(helper, shown == TAB.size(), "the tab has " + TAB.size() + ": " + shown);
            AdvancementHolder bestiary = advancements.get(NookOfTheDead.id("bestiary"));
            check(helper, bestiary.value().criteria().size() == 16, "A Catalogue of the Dead asks for sixteen kinds: " + bestiary.value().criteria().size());
            helper.succeed();
        });

        // the way home walled in: a room of stone round it; a plank of it (what the dead break), or a hole, and it is open
        test("quest_mirror_walled_in_by_what_the_dead_cannot_break", helper -> {
            ServerLevel level = helper.getLevel();
            BlockPos mirror = helper.absolutePos(new BlockPos(2, 2, 2));
            for (BlockPos at : BlockPos.betweenClosed(mirror.offset(-2, -1, -2), mirror.offset(2, 3, 2))) {
                level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
            }
            for (BlockPos at : BlockPos.betweenClosed(mirror.offset(-1, 0, -1), mirror.offset(1, 2, 1))) {
                level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            }
            level.setBlockAndUpdate(mirror, Blocks.GLASS.defaultBlockState());
            level.setBlockAndUpdate(mirror.above(), Blocks.GLASS.defaultBlockState());
            check(helper, Quests.walledIn(level, mirror), "a room of stone round it walls it in");
            level.setBlockAndUpdate(mirror.offset(2, 1, 0), Blocks.OAK_PLANKS.defaultBlockState());
            check(helper, !Quests.walledIn(level, mirror), "a wall of planks the dead break through is no wall");
            level.setBlockAndUpdate(mirror.offset(2, 1, 0), Blocks.IRON_BLOCK.defaultBlockState());
            check(helper, Quests.walledIn(level, mirror), "iron in its place walls it in again");
            level.setBlockAndUpdate(mirror.offset(0, 3, 0), Blocks.AIR.defaultBlockState());
            check(helper, !Quests.walledIn(level, mirror), "a hole in the roof opens it");
            helper.succeed();
        });

        // one grenade, three of the mutated dead: a crowd; two, not yet
        test("quest_grenade_crowd_is_three_from_one", helper -> {
            ServerPlayer thrower = player(helper, GameType.SURVIVAL);
            thrower.snapTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(8, 1, 8))));
            ServerLevel level = helper.getLevel();
            for (int n : new int[] {2, 3}) {
                for (int k = 0; k < n; k++) {
                    MutatedZombie z = plain(helper.spawn(ZwEntities.MUTATED_ZOMBIE.get(), new BlockPos(2 + k, 1, 2)));
                    z.setHealth(1.0F);
                }
                Grenade grenade = new Grenade(level, thrower, new ItemStack(ZwItems.GRENADE.get()));
                grenade.snapTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 1, 3))));
                grenade.burst(level);
                boolean crowd = ZwAdvancements.has(thrower, "quest/grenade_crowd");
                check(helper, crowd == (n == 3), n + " killed by one grenade: " + (crowd ? "a crowd" : "not one"));
            }
            leave(helper, thrower);
            helper.succeed();
        });

        // a diary is read once, however many copies of it; one of the capital's own is the capital's diary
        test("quest_diaries_read_count_each_once", helper -> {
            ServerPlayer reader = player(helper, GameType.SURVIVAL);
            ItemStack first = Diaries.book(helper.getLevel().getRandom(), Diaries.Place.CAPITAL);
            Diaries.open(reader, first);
            check(helper, ZwStats.get(reader, ZwStats.DIARIES_READ) == 1, "one read: " + ZwStats.get(reader, ZwStats.DIARIES_READ));
            check(helper, ZwAdvancements.has(reader, "quest/capital_diary"), "the capital's own, found there, is the capital's diary");
            Diaries.open(reader, first.copy());
            check(helper, ZwStats.get(reader, ZwStats.DIARIES_READ) == 1, "the same one again is not another: " + ZwStats.get(reader, ZwStats.DIARIES_READ));
            leave(helper, reader);
            helper.succeed();
        });

        // a night seen through: there at dusk and at the next day; not safe in a Dark Matter's reach, so not held out
        test("if_quest_a_night_seen_through_is_counted", 200, helper -> {
            MinecraftServer server = helper.getLevel().getServer();
            ServerLevel level = helper.getLevel();
            ServerPlayer player = player(helper, GameType.SURVIVAL);
            var clock = level.dimensionTypeRegistration().value().defaultClock().orElseThrow();
            long was = server.clockManager().getInstance(clock).totalTicks();
            long day = Math.floorDiv(was, 24000L) + 1;
            server.clockManager().setTotalTicks(clock, day * 24000L + 12500);
            Quests.night(player, level);
            check(helper, player.getData(Quests.NIGHT).day() == day, "watched from dusk: " + player.getData(Quests.NIGHT));
            server.clockManager().setTotalTicks(clock, day * 24000L + 18000);
            Quests.night(player, level);
            check(helper, ZwStats.get(player, ZwStats.IF_NIGHTS) == 0, "not through yet at midnight");
            server.clockManager().setTotalTicks(clock, (day + 1) * 24000L + 100);
            Quests.night(player, level);
            check(helper, ZwStats.get(player, ZwStats.IF_NIGHTS) == 1, "through by morning: " + ZwStats.get(player, ZwStats.IF_NIGHTS));
            check(helper, !ZwAdvancements.has(player, "quest/holdout"), "out of a Dark Matter's reach, it was not held out");
            server.clockManager().setTotalTicks(clock, (day + 1) * 24000L + 14500);
            Quests.night(player, level);
            check(helper, player.getData(Quests.NIGHT).day() < 0, "come after dusk, the night is not being watched");
            server.clockManager().setTotalTicks(clock, was);
            leave(helper, player);
            helper.succeed();
        });

        // the places, worked out from the seed: a gallery is the mine's or the sewers'; the castle keep has a top storey
        test("quest_places_are_found_where_the_town_laid_them", helper -> {
            long seed = helper.getLevel().getSeed();
            int g = Tunnels.GRID;
            int found = 0;
            for (int gx = -200; gx <= 200 && found == 0; gx++) {
                for (int gz = -200; gz <= 200 && found == 0; gz++) {
                    if (Tunnels.dug(seed, gx, gz, true)) {
                        found = Places.tunnel(seed, gx * g + g / 2, Tunnels.FLOOR, gz * g);
                        check(helper, found != 0, "along a gallery dug east from " + gx + "," + gz + " is a gallery");
                        check(helper, Places.tunnel(seed, gx * g + g / 2, Tunnels.FLOOR + 10, gz * g) == 0, "ten above it, not");
                    }
                }
            }
            check(helper, found != 0, "a gallery somewhere near");
            int[] c = dev.nookofthedead.world.Capital.centre(seed);
            int top = Places.castleTopFloor() + 1;
            boolean any = false;
            for (int dx = -30; dx <= 30 && !any; dx++) {
                for (int dz = -30; dz <= 30 && !any; dz++) {
                    any = Places.castleTop(seed, c[0] + dx, top, c[1] + dz);
                }
            }
            check(helper, any, "the castle keep's top storey is somewhere over the capital's middle");
            check(helper, !Places.castleTop(seed, c[0], top - 12, c[1]), "two storeys down is not the top");
            helper.succeed();
        });
    }

    private QuestTests() {}
}
