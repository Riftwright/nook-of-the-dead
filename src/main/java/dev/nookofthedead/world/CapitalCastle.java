package dev.nookofthedead.world;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * The capital's crag and the castle on it ({@link Capital}): a rock standing up out of the city, cliffs on every side,
 * one road cut up round it - half a turn from its foot, where the main avenue comes in, to the castle's gate on top.
 * <p>
 * The rock and its road are drawn here, a column at a time. The castle is one building, one template
 * ({@link #TEMPLATE}; drawn by {@code build_world/castle}, saved out of the game), set down whole on the rock's top, each
 * chunk its own part of it: inside a wall with its towers, the gatehouse shut and blocked from within; the keep, its
 * stores below and the king's room at its head, a great stair beside it up to the look-out; the great hall with its feast
 * still on the tables and a tree up through its roof; the chapel over the crypt that was boarded from outside; kitchen,
 * barracks and smithy along the back wall, the garden and the graves. Five and twenty years open to the weather.
 * <p>
 * Its gate looks south in every capital ({@link Capital#site}: the river's way is always the same), so it is never turned.
 */
final class CapitalCastle {
    /** The keep: its middle {@link #KEEP_F} back of the castle's middle, {@link #KEEP_HALF} each way; its storeys. */
    static final int KEEP_F = -12;
    static final int KEEP_HALF = 10;
    static final int KEEP_STOREY = 6;
    static final int KEEP_STOREYS = 7;
    /** How far out the curtain wall's outer face is. */
    static final int CURTAIN = 38;
    /** The castle, all of it; its middle {@link #HALF} in from its corner each way, its ground {@link #UNDER} up in it. */
    static final net.minecraft.resources.Identifier TEMPLATE = dev.nookofthedead.NookOfTheDead.id("capital/castle");
    static final int HALF = 47;
    static final int UNDER = 10;
    /** Of the casks, crates and chests no sign of the builder's speaks of, how many in a hundred were never worth opening. */
    private static final int BARE = 60;
    /** Half the road up's width. */
    static final double RAMP_HALF = 2.7;

    /** The road up's radius {@code u} of the way up (0 at its foot, 1 at the castle's gate). */
    static double rampRadius(double u, double foot) {
        double start = foot - 1.5;
        double end = Capital.R_TOP + 6;
        return start + (end - start) * u;
    }

    /**
     * How far up the road the column toward {@code angle} is, 0 to 1, or NaN where the road does not pass: from where the
     * main avenue reaches the crag (it winds; in game the road began beside it, behind rock) half round to the castle's
     * gate, opposite the avenue's.
     */
    static double rampU(Capital.Site s, double angle) {
        double a0 = Capital.wrap(Capital.avenue(s, 0, Capital.R_CRAG) - s.gate(0)) - 0.08;
        double phi = Capital.wrap(angle - s.gate(0));
        if (phi < a0 - 0.04) {
            phi += Math.PI * 2;
        }
        if (phi > Math.PI + 0.06) {
            return Double.NaN;
        }
        return Math.max(0, Math.min(1, (phi - a0) / (Math.PI - a0)));
    }

    /** The ground at the ramp's foot: the city's where the main avenue meets the crag. */
    static double rampFoot(Capital.Site s) {
        double g = Capital.avenue(s, 0, Capital.R_CRAG);
        double foot = Capital.cragFoot(s, g);
        return Capital.city(s, s.x() + Math.cos(g) * (foot + 4), s.z() + Math.sin(g) * (foot + 4));
    }

    /** The crag's rock at ({@code x}, {@code z}), {@code r} out toward {@code angle}, its foot at {@code foot}. */
    static double rock(Capital.Site s, int x, int z, double r, double angle, double foot) {
        double footGround = Capital.city(s, s.x() + Math.cos(angle) * foot, s.z() + Math.sin(angle) * foot);
        double t = Math.max(0, Math.min(1, (foot - r) / (foot - Capital.R_TOP)));
        double rough = (Town.noise(s.seed(), x, z, 6.0, 350) - 0.5) * 6 * (1 - Math.abs(2 * t - 1));
        double ledges = Math.floor((Town.noise(s.seed(), x, z, 11.0, 351)) * 3) * (t > 0.2 && t < 0.85 ? 1 : 0);
        double h = footGround + (Capital.TOP - 1 - footGround) * Math.pow(t, 0.42) + rough + ledges;
        return Math.min(Capital.TOP - 1, h);
    }

    /** What column ({@code x}, {@code z}) on the crag is: the castle's top, the road up, or the rock. */
    static Capital.Column column(Capital.Site s, int x, int z, double r, double angle, double foot, double river) {
        if (r < Capital.R_TOP + 4) {
            return new Capital.Column(Capital.Kind.CASTLE, Capital.TOP, 0, 0, 0, 0, 0, r, angle, river);
        }
        double u = rampU(s, angle);
        double rock = rock(s, x, z, r, angle, foot);
        if (!Double.isNaN(u)) {
            double rr = rampRadius(u, foot);
            double h0 = rampFoot(s);
            double h = h0 + (Capital.TOP - h0) * u;
            if (Math.abs(r - rr) < RAMP_HALF) {
                int ground = (int) Math.floor(h);
                // the parapet on the drop side; the fraction for a slab's half step
                return new Capital.Column(Capital.Kind.RAMP, ground, 0, 0, h - ground, r - rr, 0, r, angle, river);
            }
            double footGround = Capital.city(s, s.x() + Math.cos(angle) * foot, s.z() + Math.sin(angle) * foot);
            if (r > rr) {
                // below the road on the drop side: the rock falls away from its parapet, down to the city
                rock = Math.max(footGround, Math.min(rock, h - 1 - (r - rr - RAMP_HALF) * 2.2));
            } else {
                rock = Math.max(rock, h + 3);                                      // above it on the cliff side
            }
        }
        return new Capital.Column(Capital.Kind.CRAG, (int) Math.round(Math.min(Capital.TOP - 1, rock)), 0, 0, 0, 0, 0, r, angle, river);
    }

    // --- drawing ------------------------------------------------------------------------------------------------------

    /** Draws a column of the crag or the ramp. */
    static void drawCrag(WorldGenLevel level, Capital.Site s, Capital.Column c, int x, int z, BoundingBox box, BlockPos.MutableBlockPos at) {
        int top = c.ground();
        for (int y = Capital.WATER - 6; y <= top; y++) {
            set(level, box, at.set(x, y, z), rockBlock(s, x, y, z));
        }
        if (c.kind() == Capital.Kind.RAMP) {
            double frac = c.edge();
            boolean parapet = c.party() > 1.9 && rampU(s, c.angle()) > 0.08;      // the drop side's edge, once there is a drop
            BlockState paving = ((x * 3 + z) % 5 == 0 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS).defaultBlockState();
            set(level, box, at.set(x, top, z), CapitalHouses.weather(s, paving.getBlock(), x, top, z, false).defaultBlockState());
            for (int y = top + 1; y <= top + 5; y++) {
                set(level, box, at.set(x, y, z), Blocks.AIR.defaultBlockState());
            }
            if (parapet) {
                set(level, box, at.set(x, top + 1, z), CapitalDraw.along(Blocks.STONE_BRICK_WALL.defaultBlockState(), CapitalDraw.tangent(c.angle())));
            } else if (frac >= 0.5) {
                set(level, box, at.set(x, top + 1, z), Blocks.STONE_BRICK_SLAB.defaultBlockState());
            } else {
                // up the last of the road, the petitioners: fallen where the arrows and the crush left them
                long h = Math.floorMod(Town.hash(s.seed(), x, z, 409), 100L);
                if (rampU(s, c.angle()) > 0.7 && h < 12) {
                    net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(h * 7919 + x);
                    Markers.remains(level, at.set(x, top + 1, z).immutable(), Direction.Plane.HORIZONTAL.getRandomDirection(random), random,
                            new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER));
                }
            }
            return;
        }
        // the rock's face: grass and moss where it lies flat enough, a shrub, vines down the cliffs
        long r = Math.floorMod(Town.hash(s.seed(), x, z, 352), 1000L);
        double cover = Town.noise(s.seed(), x, z, 5.0, 353);
        for (int y = top + 1; y <= Capital.TOP + 4; y++) {
            set(level, box, at.set(x, y, z), Blocks.AIR.defaultBlockState());
        }
        if (cover < 0.4) {
            set(level, box, at.set(x, top, z), (cover < 0.25 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK).defaultBlockState());
            if (r < 90) {
                set(level, box, at.set(x, top + 1, z), (r < 30 ? Blocks.FERN : r < 60 ? Blocks.SHORT_GRASS : Blocks.SWEET_BERRY_BUSH).defaultBlockState());
            }
        }
    }

    static BlockState rockBlock(Capital.Site s, int x, int y, int z) {
        double v = Town.noise(s.seed(), x + y * 5, z - y * 3, 4.0, 354);
        Block b = v < 0.35 ? Blocks.STONE : v < 0.55 ? Blocks.ANDESITE : v < 0.7 ? Blocks.TUFF : v < 0.85 ? Blocks.COBBLESTONE : Blocks.MOSSY_COBBLESTONE;
        return b.defaultBlockState();
    }

    /** The castle's own axes at ({@code x}, {@code z}): forward to the gate, across; from its middle. */
    static double[] local(Capital.Site s, double x, double z) {
        double g = s.gate(0) + Math.PI;
        double dx = x + 0.5 - s.x();
        double dz = z + 0.5 - s.z();
        double f = dx * Math.cos(g) + dz * Math.sin(g);
        double l = -dx * Math.sin(g) + dz * Math.cos(g);
        return new double[] {f, l};
    }

    /** The way out (forward) as a direction of the world, the nearest of the four. */
    static Direction forward(Capital.Site s) {
        double g = s.gate(0) + Math.PI;
        return Direction.getApproximateNearest(Math.cos(g), 0, Math.sin(g));
    }

    /** Draws a column of the rock under the castle, and the air over it: the castle itself is set down after ({@link #place}). */
    static void draw(WorldGenLevel level, Capital.Site s, int x, int z, BoundingBox box, BlockPos.MutableBlockPos at) {
        for (int y = Capital.WATER - 6; y <= Capital.TOP; y++) {
            set(level, box, at.set(x, y, z), rockBlock(s, x, y, z));
        }
        for (int y = Capital.TOP + 1; y <= Capital.TOP + 12; y++) {
            set(level, box, at.set(x, y, z), Blocks.AIR.defaultBlockState());
        }
    }

    /** The castle's corner in the world: where its template goes. */
    static BlockPos origin(Capital.Site s) {
        return new BlockPos(s.x() - HALF, Capital.TOP - UNDER, s.z() - HALF);
    }

    /**
     * Sets down this chunk's part of the castle, every column of the rock round it drawn: its blocks as they were saved
     * (their shapes too - the chunk beside may not stand yet), its frames and stands, then what its signs say. The ones only
     * the castle has: the king; his chest; the three diaries that are always where they were written; those who died at its
     * gate, their petition still in their hands.
     */
    static void place(WorldGenLevel level, Capital.Site s, BoundingBox box) {
        BlockPos origin = origin(s);
        if (box.maxX() < origin.getX() || box.minX() > origin.getX() + 2 * HALF || box.maxZ() < origin.getZ() || box.minZ() > origin.getZ() + 2 * HALF) {
            return;
        }
        StructureTemplate template = level.getLevel().getServer().getStructureTemplateManager().get(TEMPLATE).orElse(null);
        if (template == null) {
            return;
        }
        StructurePlaceSettings settings = new StructurePlaceSettings().setBoundingBox(box).setKnownShape(true);
        template.placeInWorld(level, origin, origin, settings, RandomSource.create(s.seed() ^ box.minX() * 31L ^ box.minZ()), 2);
        Set<BlockPos> other = new HashSet<>();
        for (Markers.Marker marker : Markers.of(template)) {
            String[] words = marker.text().substring(1, marker.text().length() - 1).split(" ");
            boolean ours = switch (words[0]) {
                case "king", "treasury", "petitioner" -> true;
                case "diary" -> words.length > 1;
                default -> false;
            };
            if (!ours) {
                continue;
            }
            other.add(marker.local());
            BlockPos at = origin.offset(marker.local());
            if (!box.isInside(at)) {
                continue;
            }
            Direction facing = Markers.facing(marker.sign());
            RandomSource random = RandomSource.create(s.seed() ^ at.asLong());
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            switch (words[0]) {
                case "king" -> {
                    level.setBlock(at, Blocks.CARPET.red().defaultBlockState(), 2);
                    CapitalStory.king(level, s, at, box);
                }
                case "treasury" -> CapitalStory.treasury(level, box, at, facing);
                case "petitioner" -> Markers.remains(level, at, facing, random, new ItemStack(Items.PAPER));
                default -> Props.pile(level, box, at, 1, facing.toYRot(), random, () -> Diaries.book(Integer.parseInt(words[1])));
            }
        }
        Set<BlockPos> casks = Set.copyOf(Markers.autos(template));
        Markers.apply(level, template, origin, settings, box, s.seed(), local -> other.contains(local)
                || casks.contains(local) && Math.floorMod(Town.hash(s.seed(), local.getX() * 128 + local.getY(), local.getZ(), 411), 100L) < BARE);
    }

    /** What its builder's signs may say. */
    private static final Set<String> WORDS = Set.of("king", "treasury", "petitioner", "diary", "remains", "zombie", "elite", "loot", "potion", "brew");

    /** What is wrong with the castle's template for the capital of {@code seed}, or null: for the tests. */
    static String problem(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager templates, long seed) {
        Capital.Site s = Capital.site(seed);
        if (forward(s) != Direction.SOUTH) {
            return "its gate looks " + forward(s) + ", the template's south";
        }
        StructureTemplate template = templates.get(TEMPLATE).orElse(null);
        if (template == null) {
            return "no template";
        }
        if (template.getSize().getX() != 2 * HALF + 1 || template.getSize().getZ() != 2 * HALF + 1) {
            return "its size " + template.getSize();
        }
        java.util.Map<String, Integer> said = new java.util.TreeMap<>();
        BlockPos origin = origin(s);
        for (Markers.Marker marker : Markers.of(template)) {
            String text = marker.text();
            String word = text.substring(1, text.length() - 1).split(" ")[0];
            if (!WORDS.contains(word)) {
                return "a sign that says nothing: " + text + " at " + marker.local();
            }
            if (word.equals("loot") && marker.container() == null) {
                return "nothing to fill beside " + text + " at " + marker.local();
            }
            said.merge(text, 1, Integer::sum);
            BlockPos at = origin.offset(marker.local());
            boolean his = text.equals("[king]") || text.equals("[treasury]") || text.equals("[diary 46]");
            if (his && !Places.castleTop(seed, at.getX(), at.getY(), at.getZ())) {
                return text + " is not in the king's room: " + marker.local();
            }
            if (word.equals("zombie") && Places.castleTop(seed, at.getX(), at.getY(), at.getZ())) {
                return "someone else is in the king's room: " + marker.local();
            }
        }
        for (String once : new String[] {"[king]", "[treasury]", "[diary 46]", "[diary 47]", "[diary 56]"}) {
            if (said.getOrDefault(once, 0) != 1) {
                return once + " " + said.getOrDefault(once, 0) + " times";
            }
        }
        return null;
    }

    /**
     * A round tower's column in its own terms: {@code along} out from the capital's (or the castle's) middle through the
     * tower's, {@code side} across that, from the tower's middle.
     */
    record Tower(double along, double side, double ux, double uz, double radius, double tr) {
        static Tower of(Capital.Site s, double tx, double tz, int x, int z, double radius) {
            double ox = tx - s.x();
            double oz = tz - s.z();
            double len = Math.hypot(ox, oz);
            double ux = ox / len;
            double uz = oz / len;
            double dx = x + 0.5 - tx;
            double dz = z + 0.5 - tz;
            return new Tower(dx * ux + dz * uz, -dx * uz + dz * ux, ux, uz, radius, len);
        }

        /** On the side toward the middle, in line with the tower's own: its door. */
        boolean inward() {
            return this.along < 0 && Math.abs(this.side) < 1.2;
        }

        /** Where the wall from {@code from} to {@code to} out of the middle runs through the tower's shell. */
        boolean onWall(double from, double to) {
            double r = this.tr + this.along;
            return r >= from && r < to && Math.abs(this.side) > 1;
        }

        /** The ladder's column: inside, against the shell on the far side from the door. */
        boolean ladder() {
            return this.along > this.radius - 2.6 && this.along <= this.radius - 1.6 && Math.abs(this.side) < 0.6;
        }

        Direction ladderFacing() {
            return Direction.getApproximateNearest(-this.ux, 0, -this.uz);
        }
    }

    static void set(WorldGenLevel level, BoundingBox box, BlockPos at, BlockState state) {
        if (box.isInside(at)) {
            level.setBlock(at, state, 2);
        }
    }

    private CapitalCastle() {}
}
