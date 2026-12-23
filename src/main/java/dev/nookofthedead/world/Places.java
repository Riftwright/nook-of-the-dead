package dev.nookofthedead.world;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;


import dev.nookofthedead.ZwAdvancements;
import dev.nookofthedead.ZwStats;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Where in the fallen world a player is, as the town laid it out (the quest book's, 2026-11-29): the places a quest sends
 * one to - a roof camp, the covered market, a church of "salvation", a board-walled block, the galleries, a hideout, a
 * shelter, the sewers, a village of the dead, the sand's town, a small sea, a peak, the capital - and the places of the
 * story the tab's advancements are for. All worked out from the seed, as the town itself is: nothing read from the blocks
 * but a roof camp's fire and a peak's ground.
 */
public final class Places {
    /** The kinds of the If's ground the quest book counts, fifteen. */
    public enum Ground { CENTRE, OLD_TOWN, RESIDENTIAL, OUTSKIRTS, WASTE, SETTLEMENT, FARM, WILD, DESERT, SEA, PEAK, CAPITAL, MINE, SEWER, SHELTER }

    /** Called once a second for each player over there ({@link dev.nookofthedead.Quests}). */
    public static void look(ServerPlayer player, ServerLevel level) {
        long seed = level.getSeed();
        int x = player.getBlockX();
        int y = player.getBlockY();
        int z = player.getBlockZ();
        int bx = Math.floorDiv(x, Town.BLOCK);
        int bz = Math.floorDiv(z, Town.BLOCK);
        Ground ground = region(level, seed, x, y, z);
        List<String> seen = player.getData(dev.nookofthedead.Quests.REGIONS);
        if (!seen.contains(ground.name())) {
            List<String> more = new ArrayList<>(seen);
            more.add(ground.name());
            player.setData(dev.nookofthedead.Quests.REGIONS, List.copyOf(more));
            ZwStats.add(player, ZwStats.REGIONS_VISITED);
        }
        switch (ground) {
            case MINE -> ZwAdvancements.quest(player, "place_mine");
            case SEWER -> ZwAdvancements.quest(player, "place_sewer");
            case SHELTER -> ZwAdvancements.quest(player, "place_shelter");
            case SEA -> ZwAdvancements.quest(player, "place_small_sea");
            case DESERT -> ZwAdvancements.quest(player, "place_desert_town");
            default -> {}
        }
        if (ground == Ground.PEAK && peakTop(level, seed, x, y, z)) {
            ZwAdvancements.quest(player, "place_peak");
        }
        if (hideout(seed, x, y, z)) {
            ZwAdvancements.quest(player, "place_hideout");
        }
        if (Capital.owns(seed, x, z)) {
            int[] c = Capital.centre(seed);
            if (Math.hypot(x + 0.5 - c[0], z + 0.5 - c[1]) < Capital.WALL && y >= Town.SURFACE - 8) {
                ZwAdvancements.quest(player, "place_capital");
            }
            if (castleTop(seed, x, y, z)) {
                ZwAdvancements.award(player, "castle_top");
            }
        }
        if (y >= Town.SURFACE - 8 && Traces.quarantined(seed, bx, bz) && Town.ground(seed, x, z) == Town.Ground.LOT) {
            ZwAdvancements.quest(player, "place_compound");
        }
        if (y >= Town.SURFACE - 10 && village(seed, x, z)) {
            ZwAdvancements.quest(player, "place_zombie_village");
        }
        if (Refuge.inside(level, player.blockPosition())) {
            ZwAdvancements.quest(player, "sealed_room");
            if (player.tickCount % 100 == 0) {
                refuge(player, level);
            }
        }
        if (y >= Town.SURFACE - 4) {
            for (Town.Lot lot : Town.lots(seed, bx, bz)) {
                if (lot.covers(x, z)) {
                    lots(player, level, seed, lot, x, y, z);
                }
            }
        }
        story(player, seed, x, y, z);
    }

    /** What of the town's buildings {@code player}, over {@code lot}, is in. */
    private static void lots(ServerPlayer player, ServerLevel level, long seed, Town.Lot lot, int x, int y, int z) {
        if (lot.use() != Town.Use.BUILDING) {
            return;
        }
        int cx = lot.corner().getX();
        int cz = lot.corner().getZ();
        int floor = lot.corner().getY();
        if (lot.building().map(Market.ID::equals).orElse(false) && x >= cx + 3 && x <= cx + 28 && z >= cz + 3 && z <= cz + 28
                && y >= floor && y < floor + 7) {
            ZwAdvancements.quest(player, "place_market");
        }
        if (lot.building().map(Town.INSTITUTE::equals).orElse(false) && y >= floor - 2) {
            ZwAdvancements.award(player, "institute_map");
        }
        boolean whole = Traces.fall(lot, District.of(seed, Math.floorDiv(x, Town.BLOCK), Math.floorDiv(z, Town.BLOCK))) == null
                && !Desert.on(seed, lot);
        if (!whole) {
            return;
        }
        if (Rooftops.camp(lot) != null) {
            BlockPos camp = Rooftops.standing(level, lot);
            if (camp != null && Math.abs(x - camp.getX()) <= 2 && Math.abs(z - camp.getZ()) <= 2 && Math.abs(y - camp.getY()) <= 1) {
                ZwAdvancements.quest(player, "place_rooftop_camp");
            }
        }
        if (Salvation.theirs(lot)) {
            BoundingBox nave = nave(level, lot);
            if (nave != null && x >= nave.minX() && x <= nave.maxX() && z >= nave.minZ() && z <= nave.maxZ()
                    && y >= nave.minY() && y <= nave.minY() + 8) {
                ZwAdvancements.quest(player, "place_white_church");
            }
        }
    }

    /** The nave of {@code lot}'s church of "salvation", in the world. */
    private static @Nullable BoundingBox nave(ServerLevel level, Town.Lot lot) {
        StructureTemplate template = lot.building().flatMap(id -> level.getServer().getStructureTemplateManager().get(id)).orElse(null);
        if (template == null) {
            return null;
        }
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(lot.rotation()).setMirror(lot.mirror());
        BlockPos o = Town.placedAt(lot, template);
        BlockPos a = StructureTemplate.calculateRelativePosition(settings, new BlockPos(Salvation.NAVE.minX(), Salvation.NAVE.minY(),
                Salvation.NAVE.minZ())).offset(o);
        BlockPos b = StructureTemplate.calculateRelativePosition(settings, new BlockPos(Salvation.NAVE.maxX(), Salvation.NAVE.maxY(),
                Salvation.NAVE.maxZ())).offset(o);
        return BoundingBox.fromCorners(a, b);
    }

    /**
     * In the refuge: its way in shut again; its line at work - a rock tower's chest with something in it, the ore lane's
     * with the nuggets raw ore comes out as (Refuge#TOWERS: the four rock lanes, then the ore lane).
     */
    private static void refuge(ServerPlayer player, ServerLevel level) {
        if (!ZwAdvancements.has(player, "quest/sealed_room_closed") && RefugeRooms.shutAgain(level, player.blockPosition())) {
            ZwAdvancements.quest(player, "sealed_room_closed");
        }
        if (ZwAdvancements.has(player, "quest/line_running") && ZwAdvancements.has(player, "quest/line_fifth_lane")) {
            return;
        }
        long seed = level.getSeed();
        Town.Lot lot = Town.lots(seed, Math.floorDiv(player.getBlockX(), Town.BLOCK), Math.floorDiv(player.getBlockZ(), Town.BLOCK)).stream()
                .filter(l -> l.building().map(Town.INSTITUTE::equals).orElse(false)).findFirst().orElse(null);
        StructureTemplate deep = level.getServer().getStructureTemplateManager().get(Town.INSTITUTE_DEEP).orElse(null);
        if (lot == null || deep == null) {
            return;
        }
        BlockPos under = Town.deepOrigin(lot, deep);
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(lot.rotation()).setMirror(lot.mirror());
        for (int k = 0; k < Refuge.TOWERS.length; k++) {
            boolean ore = k == Refuge.TOWERS.length - 1;
            for (int dx = 0; dx <= 1; dx++) {
                for (int y = 1; y <= 2; y++) {
                    for (int z = 56; z <= 58; z++) {
                        BlockPos at = StructureTemplate.calculateRelativePosition(settings, new BlockPos(Refuge.TOWERS[k] + dx, y, z)).offset(under);
                        if (level.isLoaded(at) && level.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
                            for (int i = 0; i < chest.getContainerSize(); i++) {
                                net.minecraft.world.item.ItemStack s = chest.getItem(i);
                                if (s.isEmpty()) {
                                    continue;
                                }
                                if (!ore) {
                                    ZwAdvancements.quest(player, "line_running");
                                } else if (s.is(net.minecraft.world.item.Items.IRON_NUGGET) || s.is(net.minecraft.world.item.Items.GOLD_NUGGET)
                                        || s.is(net.minecraft.world.item.Items.COPPER_NUGGET)) {
                                    ZwAdvancements.quest(player, "line_fifth_lane");
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** The places of the road's end: the second institute's hall, the tower's relays, the base, its laboratory from above. */
    private static void story(ServerPlayer player, long seed, int x, int y, int z) {
        Ascent.Site site = Ascent.site(seed);
        if (Math.abs(x - site.x()) > Ascent.REACH + 30 || Math.abs(z - site.z()) > Ascent.REACH + 30) {
            return;
        }
        if (Math.abs(x - site.x()) < 7 && z - site.z() > -4 && z - site.z() < 12 && y >= site.ground() + 1 && y <= site.ground() + 5) {
            ZwAdvancements.award(player, "far_institute");
        }
        BlockPos c = Tower.centre(site);
        int dx = x - c.getX();
        int dz = z - c.getZ();
        int[] decks = {Tower.R1, Tower.R2, Tower.R3};
        for (int i = 0; i < decks.length; i++) {
            if (dx >= 8 && dx <= 11 && dz >= -5 && dz <= 5 && y >= decks[i] + 1 && y <= decks[i] + 4) {
                ZwAdvancements.quest(player, "waypoint_" + (i + 1));
            }
        }
        if (Math.abs(dx) <= 24 && Math.abs(dz) <= 24 && Math.abs(dx) + Math.abs(dz) <= 36 && y >= Tower.BASE + 1 && y <= Tower.BASE + 21) {
            ZwAdvancements.award(player, "sky_base");
        }
        // the laboratory: walked onto its roof first, then down inside (the hub's way in is caved in and sealed)
        if (Math.abs(dx) <= 8 && dz >= -22 && dz <= -13 && y >= Tower.BASE + 10 && y <= Tower.BASE + 12) {
            player.setData(dev.nookofthedead.Quests.ON_LAB_ROOF, true);
        }
        if (Math.abs(dx) <= 7 && dz >= -21 && dz <= -14 && y >= Tower.BASE + 1 && y <= Tower.BASE + 8 && player.getData(dev.nookofthedead.Quests.ON_LAB_ROOF)) {
            ZwAdvancements.quest(player, "lab_from_roof");
        }
    }

    /** The kind of ground at ({@code x}, {@code y}, {@code z}): underground first, then the capital, a sea, a peak, the quarter. */
    public static Ground region(ServerLevel level, long seed, int x, int y, int z) {
        int tunnel = tunnel(seed, x, y, z);
        if (tunnel != 0) {
            return tunnel == 2 ? Ground.SEWER : Ground.MINE;
        }
        if (shelter(seed, x, y, z)) {
            return Ground.SHELTER;
        }
        if (Capital.owns(seed, x, z)) {
            return Ground.CAPITAL;
        }
        Terrain.Sea sea = Terrain.sea(seed, x, z);
        if (sea != null && sea.in(x, z) > -10) {
            return Ground.SEA;
        }
        Terrain.Peak peak = Terrain.peak(seed, x, z);
        if (peak != null && peak.up(x, z) > 0.3) {
            return Ground.PEAK;
        }
        return switch (District.of(seed, Math.floorDiv(x, Town.BLOCK), Math.floorDiv(z, Town.BLOCK))) {
            case CENTRE -> Ground.CENTRE;
            case OLD_TOWN -> Ground.OLD_TOWN;
            case RESIDENTIAL -> Ground.RESIDENTIAL;
            case OUTSKIRTS -> Ground.OUTSKIRTS;
            case WASTE -> Ground.WASTE;
            case SETTLEMENT -> Ground.SETTLEMENT;
            case FARM -> Ground.FARM;
            case WILD -> Ground.WILD;
            case DESERT -> Ground.DESERT;
        };
    }

    /** Standing on a peak's summit: near its top and on its ground. */
    static boolean peakTop(ServerLevel level, long seed, int x, int y, int z) {
        Terrain.Peak peak = Terrain.peak(seed, x, z);
        return peak != null && peak.up(x, z) >= 0.9 && y >= level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
    }

    /** 0 not in the galleries, 1 the old mine's, 2 the sewers'. */
    public static int tunnel(long seed, int x, int y, int z) {
        int f = Tunnels.FLOOR;
        if (y < f - 1 || y > f + 5) {
            return 0;
        }
        int g = Tunnels.GRID;
        int rx = Math.floorDiv(x + g / 2, g);
        int rz = Math.floorDiv(z + g / 2, g);
        int dx = x - rx * g;
        int dz = z - rz * g;
        if (Math.abs(dx) <= 4 && Math.abs(dz) <= 4 && Tunnels.reachedAt(seed, rx, rz)) {
            boolean bloom = Tunnels.bloomAt(seed, rx, rz);
            int kind = Tunnels.crossingAt(seed, rx, rz);
            int r = bloom ? 4 : kind == 1 ? 3 : 1;
            int top = bloom ? f + 5 : kind == 1 ? f + Tunnels.HIGH : f + Tunnels.HIGH - 1;
            if (Math.abs(dx) <= r && Math.abs(dz) <= r && y <= top) {
                return Tunnels.sewer(seed, rx, rz) ? 2 : 1;
            }
        }
        if (y <= f + Tunnels.HIGH - 1 && Math.abs(dz) <= 1 && Tunnels.dug(seed, Math.floorDiv(x, g), rz, true)) {
            return Tunnels.sewer(seed, Math.floorDiv(x, g), rz) ? 2 : 1;
        }
        if (y <= f + Tunnels.HIGH - 1 && Math.abs(dx) <= 1 && Tunnels.dug(seed, rx, Math.floorDiv(z, g), false)) {
            return Tunnels.sewer(seed, rx, Math.floorDiv(z, g)) ? 2 : 1;
        }
        return 0;
    }

    /** In the room behind a gallery's door. */
    static boolean hideout(long seed, int x, int y, int z) {
        if (y < Tunnels.FLOOR || y > Tunnels.FLOOR + 2) {
            return false;
        }
        int g = Tunnels.GRID;
        int gx = Math.floorDiv(x, g);
        int gz = Math.floorDiv(z, g);
        int lx = x - gx * g;
        int lz = z - gz * g;
        return lx >= 11 && lx <= 15 && lz >= 3 && lz <= 7 && Tunnels.hideoutAt(seed, gx, gz, true)
                || lx >= 3 && lx <= 7 && lz >= 5 && lz <= 9 && Tunnels.hideoutAt(seed, gx, gz, false);
    }

    /** In a shelter under a dry well: its hall, its passages and rooms. */
    static boolean shelter(long seed, int x, int y, int z) {
        var found = Shelters.at(seed, Math.floorDiv(x, Town.BLOCK), Math.floorDiv(z, Town.BLOCK));
        if (found.isEmpty()) {
            return false;
        }
        BlockPos w = found.get().well();
        int dx = x - w.getX();
        int dz = z - w.getZ();
        return (Math.abs(dx) <= 3 && Math.abs(dz) <= 13 || Math.abs(dz) <= 3 && Math.abs(dx) <= 13) && y >= w.getY() + 1 && y <= w.getY() + 4;
    }

    /** Whether ({@code x}, {@code z}) is in a zombie village. */
    public static boolean village(long seed, int x, int z) {
        return Vanilla.stands(seed, Math.floorDiv(x, Town.BLOCK), Math.floorDiv(z, Town.BLOCK)) && inVillage(x, z);
    }

    /** Inside a village of the dead's ring of lots. */
    static boolean inVillage(int x, int z) {
        int lx = Math.floorMod(x, Town.BLOCK);
        int lz = Math.floorMod(z, Town.BLOCK);
        return lx >= 8 && lx < 72 && lz >= 8 && lz < 72;
    }

    /** The floor of the castle keep's top storey, the king's. */
    public static int castleTopFloor() {
        return Capital.TOP + CapitalCastle.KEEP_STOREY * (CapitalCastle.KEEP_STOREYS - 1);
    }

    /** On the castle keep's top storey, the king's: the highest one can stand in it. */
    public static boolean castleTop(long seed, int x, int y, int z) {
        Capital.Site s = Capital.site(seed);
        double[] fl = CapitalCastle.local(s, x, z);
        int top = Capital.TOP + CapitalCastle.KEEP_STOREY * (CapitalCastle.KEEP_STOREYS - 1);
        return Math.abs(fl[0] - CapitalCastle.KEEP_F) <= CapitalCastle.KEEP_HALF - 1.5 && Math.abs(fl[1]) <= CapitalCastle.KEEP_HALF - 1.5
                && y > top && y < top + CapitalCastle.KEEP_STOREY;
    }

    private Places() {}
}
