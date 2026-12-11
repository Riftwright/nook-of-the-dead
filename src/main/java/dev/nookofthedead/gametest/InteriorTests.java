package dev.nookofthedead.gametest;

import static dev.nookofthedead.gametest.ZwGameTests.check;
import static dev.nookofthedead.gametest.ZwGameTests.test;

import java.util.List;
import java.util.Optional;

import dev.nookofthedead.NookOfTheDead;
import dev.nookofthedead.world.Furnish;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;

/**
 * The interiors' Nookworks 1.7 things (1.2): a house's pictures framed now and then, never a notice or a stain; a house's
 * tables laid with what was on the plates.
 */
final class InteriorTests {
    /** Houses with desks or tables, the first that has some taken. */
    static final List<String> HOUSES = List.of("xs10", "xs11", "xs12", "xs9", "s3", "s5", "s6", "xs15", "m1", "m2");

    static void register() {
        // a stand of bottles shows as many as it holds: set down by the town, or found so from before (the user's play, 2026-11-30)
        test("interior_bottle_stands_hold_what_they_show", helper -> {
            ServerLevel level = helper.getLevel();
            var three = dev.nookworks.registry.ModBlocks.PLACED_BOTTLES.get().defaultBlockState()
                    .setValue(dev.nookworks.decor.PlacedBottlesBlock.BOTTLES, 3).setValue(dev.nookworks.decor.PlacedBottlesBlock.FILLED.get(1), true);
            var info = new StructureTemplate.StructureBlockInfo(BlockPos.ZERO, three, new CompoundTag());
            var stocked = dev.nookofthedead.world.Stocked.STOCKED.processBlock(level, BlockPos.ZERO, BlockPos.ZERO, info, info, new StructurePlaceSettings(), null);
            check(helper, stocked != null && stocked.nbt() != null && stocked.nbt().getListOrEmpty("Items").size() == 3, "set down, it holds three: " + (stocked == null ? null : stocked.nbt()));
            BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
            level.setBlock(at, three, 2);
            var stand = (dev.nookworks.decor.PlacedBottlesBlockEntity) level.getBlockEntity(at);
            check(helper, stand != null && stand.count() == 0, "found as before: it showed three and held none");
            check(helper, dev.nookofthedead.world.Stocked.stock(level, at) && stand.count() == 3, "touched, it holds the three it shows: " + stand.count());
            check(helper, stand.bottle(0).is(net.minecraft.world.item.Items.GLASS_BOTTLE) && stand.bottle(1).is(net.minecraft.world.item.Items.POTION),
                    "an empty one where it shows empty, water where it shows something in it");
            check(helper, !dev.nookofthedead.world.Stocked.stock(level, at), "nothing more given to a stand that holds what it shows");
            check(helper, stand.take().is(net.minecraft.world.item.Items.GLASS_BOTTLE) && stand.count() == 2, "one taken up, two left");
            level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            // books, bowls and a chiseled shelf the same: as many as shown, set down or found
            var books = dev.nookworks.registry.ModBlocks.PLACED_BOOKS.get().defaultBlockState().setValue(dev.nookworks.decor.PlacedBooksBlock.BOOKS, 2);
            var bowls = dev.nookworks.registry.ModKitchen.PLACED_BOWLS.get().defaultBlockState().setValue(dev.nookworks.cooking.PlacedBowlsBlock.BOWLS, 2);
            var shelf = net.minecraft.world.level.block.Blocks.CHISELED_BOOKSHELF.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(1), true)
                    .setValue(net.minecraft.world.level.block.ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(4), true);
            int[] wanted = {2, 2, 2};
            int k = 0;
            for (var shown : List.of(books, bowls, shelf)) {
                var raw = new StructureTemplate.StructureBlockInfo(BlockPos.ZERO, shown, new CompoundTag());
                var set = dev.nookofthedead.world.Stocked.STOCKED.processBlock(level, BlockPos.ZERO, BlockPos.ZERO, raw, raw, new StructurePlaceSettings(), null);
                check(helper, set != null && set.nbt() != null && set.nbt().getListOrEmpty("Items").size() == wanted[k], shown.getBlock() + " set down holds " + wanted[k]);
                level.setBlock(at, shown, 2);
                check(helper, dev.nookofthedead.world.Stocked.stock(level, at), shown.getBlock() + " found empty is given what it shows");
                check(helper, !dev.nookofthedead.world.Stocked.stock(level, at), shown.getBlock() + " then needs nothing more");
                level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                k++;
            }
            helper.succeed();
        });

        // a poster three blocks across takes all nine of its blocks while a building is dressed, not its middle alone
        test("interior_a_big_poster_takes_its_whole_span", helper -> {
            CompoundTag nbt = new CompoundTag();
            nbt.putString("id", "nookworks:poster");
            nbt.putString("variant", "nookworks:chestnut_horse");
            nbt.putByte("facing", (byte) 3);                                 // east, on a wall to its west
            var info = new StructureTemplate.StructureEntityInfo(new Vec3(23.008, 5.5, 5.5), new BlockPos(23, 5, 5), nbt);
            var taken = dev.nookofthedead.world.Markers.spans(info, helper.getLevel().registryAccess());
            java.util.Set<BlockPos> blocks = new java.util.HashSet<>(taken);
            check(helper, blocks.size() == 9, "nine blocks: " + blocks);
            check(helper, blocks.contains(new BlockPos(23, 4, 4)) && blocks.contains(new BlockPos(23, 6, 6)) && !blocks.contains(new BlockPos(22, 5, 5)),
                    "across the wall's face and up it, not into the wall: " + blocks);
            nbt.putString("variant", "nookworks:carrot");
            check(helper, dev.nookofthedead.world.Markers.spans(info, helper.getLevel().registryAccess()).size() == 1, "a small one, its own block");
            helper.succeed();
        });

        // a building turned a quarter and mirrored: its frames face their walls and stay up (the user's play, 2026-11-30)
        test("if_town_frames_turned_and_mirrored_stay_up", 400, helper -> {
            ServerLevel level = helper.getLevel();
            StructureTemplate template = level.getServer().getStructureTemplateManager().get(NookOfTheDead.id("town/xs11")).orElseThrow();
            int[] loose = new int[2];
            int fixedOnes = 0;
            for (net.minecraft.world.level.block.Rotation rotation : new net.minecraft.world.level.block.Rotation[] {
                    net.minecraft.world.level.block.Rotation.CLOCKWISE_90, net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90}) {
                for (net.minecraft.world.level.block.Mirror mirror : new net.minecraft.world.level.block.Mirror[] {
                        net.minecraft.world.level.block.Mirror.LEFT_RIGHT, net.minecraft.world.level.block.Mirror.FRONT_BACK}) {
                    for (int fixed = 0; fixed < 2; fixed++) {
                        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0)).offset(0, 40, 0);
                        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation).setMirror(mirror);
                        if (fixed == 1) {
                            settings.addProcessor(dev.nookofthedead.world.Hanging.TURNED);
                        }
                        BoundingBox box = template.getBoundingBox(settings, origin);
                        template.placeInWorld(level, origin, origin, settings, RandomSource.create(7), 2);
                        var all = net.minecraft.world.phys.AABB.of(box).inflate(1);
                        for (var frame : level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, all)) {
                            if (frame.getDirection().getAxis().isHorizontal() && !frame.survives()) {
                                loose[fixed]++;
                            }
                            frame.discard();
                        }
                        for (BlockPos at : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                            level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
                        }
                        for (var thing : level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, all, e -> !(e instanceof net.minecraft.world.entity.player.Player))) {
                            thing.discard();
                        }
                    }
                }
            }
            check(helper, loose[0] > 0, "as the game sets them, some face away from their walls (the game's own order): " + loose[0]);
            check(helper, loose[1] == 0, "facing given, every one faces its wall: " + loose[1] + " loose");
            for (var facing : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                for (var rotation : net.minecraft.world.level.block.Rotation.values()) {
                    for (var mirror : net.minecraft.world.level.block.Mirror.values()) {
                        var set = dev.nookofthedead.world.Hanging.asTheGameSets(dev.nookofthedead.world.Hanging.given(facing, rotation, mirror), rotation, mirror);
                        check(helper, set == rotation.rotate(mirror.mirror(facing)), facing + " " + rotation + " " + mirror + ": " + set);
                    }
                }
            }
            helper.succeed();
        });

        test("interior_pictures_framed_now_and_then", helper -> {
            int framed = 0, stains = 0;
            for (int i = 0; i < 400; i++) {
                for (String variant : new String[] {"nookworks:fox", "nookworks:bloodstain"}) {
                    CompoundTag nbt = new CompoundTag();
                    nbt.putString("id", "nookworks:poster");
                    nbt.putString("variant", variant);
                    BlockPos at = new BlockPos(i, 3, i * 7);
                    var info = new StructureTemplate.StructureEntityInfo(Vec3.atCenterOf(at), at, nbt);
                    var out = Furnish.frames(0xF00DL, Optional.of("home")).processEntity(helper.getLevel(), BlockPos.ZERO, info, info,
                            new StructurePlaceSettings(), null);
                    boolean has = out.nbt.contains("frame");
                    if (variant.endsWith("fox")) {
                        framed += has ? 1 : 0;
                    } else {
                        stains += has ? 1 : 0;
                    }
                }
            }
            check(helper, stains == 0, "a bloodstain framed " + stains + " times");
            check(helper, framed > 120 && framed < 240, "a house's pictures framed about 45 in 100: " + framed + " of 400");
            helper.succeed();
        });
        test("interior_tables_laid", 120, helper -> {
            ServerLevel level = helper.getLevel();
            var manager = level.getServer().getStructureTemplateManager();
            BlockPos corner = helper.absolutePos(BlockPos.ZERO);
            int plates = 0, fed = 0, tried = 0;
            for (String name : HOUSES) {
                StructureTemplate t = manager.get(NookOfTheDead.id("town/" + name)).orElse(null);
                if (t == null) {
                    continue;
                }
                for (long seed = 1; seed <= 4; seed++) {
                    BlockPos origin = new BlockPos(corner.getX() + 300 + tried * 70, corner.getY() + 1, corner.getZ() - 900);
                    tried++;
                    StructurePlaceSettings settings = new StructurePlaceSettings();
                    BoundingBox box = t.getBoundingBox(settings, origin);
                    t.placeInWorld(level, origin, origin, settings, RandomSource.create(1), 2);
                    Furnish.draw(level, t, origin, settings, box, seed, Optional.of("home"));
                    for (BlockPos at : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                        if (level.getBlockEntity(at) instanceof dev.nookworks.cooking.PlateBlockEntity plate) {
                            plates++;
                            fed += plate.isEmpty() ? 0 : 1;
                        }
                    }
                }
                if (plates > 3) {
                    break;
                }
            }
            check(helper, plates > 0, "no table laid in " + tried + " houses");
            check(helper, fed > 0, "no plate with anything on it (" + plates + " plates)");
            helper.succeed();
        });
    }

    private InteriorTests() {}
}
