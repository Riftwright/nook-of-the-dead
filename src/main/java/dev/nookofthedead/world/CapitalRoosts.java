package dev.nookofthedead.world;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Where the capital's crows wheel ({@link dev.nookofthedead.entity.Crows}): over its spires and towers - the keep's spire,
 * the cathedral's crossing and its two towers, the council's clock tower, and four of the castle's wall towers - high,
 * a little above each top.
 */
public final class CapitalRoosts {
    /** The roosts of one seed, kept with it: two Ifs at once never take each other's. */
    private record Known(long seed, List<BlockPos> roosts) {}

    private static volatile Known known;

    public static List<BlockPos> of(long seed) {
        Known was = known;
        if (was != null && was.seed() == seed) {
            return was.roosts();
        }
        Capital.Site s = Capital.site(seed);
        List<BlockPos> roosts = new ArrayList<>();
        // the castle's: the great stair's tower, the keep's lantern, the gate's whole drum, the great tower at the back, the
        // one at the front left
        for (int[] tip : new int[][] {{-14, 84, 0}, {0, 79, -12}, {11, 34, 36}, {-14, 44, -35}, {-36, 29, 16}}) {
            roosts.add(new BlockPos(s.x() + tip[0], Capital.TOP + tip[1], s.z() + tip[2]));
        }
        // the cathedral: its crossing, its towers
        CapitalLandmarks.Frame c = CapitalLandmarks.cathedral(s);
        Direction in = c.front().getOpposite();
        Direction side = c.front().getClockWise();
        int mid = (CapitalLandmarks.TRANSEPT_FROM + CapitalLandmarks.TRANSEPT_TO) / 2;
        roosts.add(new BlockPos(c.x() + in.getStepX() * mid, c.level() + 50, c.z() + in.getStepZ() * mid));
        for (int b = -1; b <= 1; b += 2) {
            int off = b * (CapitalLandmarks.NAVE_W - 1);
            roosts.add(new BlockPos(c.x() + in.getStepX() * 4 + side.getStepX() * off, c.level() + 58, c.z() + in.getStepZ() * 4 + side.getStepZ() * off));
        }
        // the council's clock tower
        CapitalLandmarks.Frame h = CapitalLandmarks.hall(s);
        Direction hin = h.front().getOpposite();
        roosts.add(new BlockPos(h.x() + hin.getStepX() * 3, h.level() + 44, h.z() + hin.getStepZ() * 3));
        List<BlockPos> all = List.copyOf(roosts);
        known = new Known(seed, all);
        return all;
    }

    private CapitalRoosts() {}
}
