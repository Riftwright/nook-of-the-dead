package dev.nookofthedead.world;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Item frames (and the game's paintings) on a building both turned a quarter and mirrored, facing the way its walls do (the user's play, 2026-11-30:
 * "ワールドに入った瞬間、額縁と望遠鏡が落ちてる"). The game sets a template's blocks down mirrored, then turned, but turns a
 * hanging thing first and mirrors it after: for a quarter turn the two disagree, and such a frame faced away from its wall
 * and dropped at its first check - about one frame in twenty in the town (a diagnosis over 670 frames, 2026-11-30). Its
 * facing is given here so that the game's own order comes out where the wall's does. A half turn, or no mirror, needs
 * nothing.
 */
public final class Hanging {
    /** The processor: added to a building's placing wherever it may be mirrored and turned. */
    public static final StructureProcessor TURNED = new StructureProcessor() {
        @Override
        public StructureTemplate.StructureEntityInfo processEntity(LevelReader level, BlockPos seed, StructureTemplate.StructureEntityInfo raw,
                StructureTemplate.StructureEntityInfo info, StructurePlaceSettings settings, StructureTemplate template) {
            if (info == null) {
                return null;
            }
            if (info.nbt.getStringOr("id", "").equals("nookworks:hung_item") && !info.nbt.contains("item")) {
                return null;   // a hung thing with nothing hung: it shows nothing, and failed to save each time (two in the templates)
            }
            // an item frame (the game's, a glow one, Nookworks'), its facing in three dimensions; the game's painting, in
            // two. Nookworks' posters, labels and hung things turn themselves right (its StructureTurns), and are left be.
            boolean frame = info.nbt.contains("Facing");
            boolean painting = !frame && info.nbt.getStringOr("id", "").equals("minecraft:painting") && info.nbt.contains("facing");
            if (!frame && !painting) {
                return info;
            }
            Direction facing = frame ? Direction.from3DDataValue(info.nbt.getByteOr("Facing", (byte) 0))
                    : Direction.from2DDataValue(info.nbt.getByteOr("facing", (byte) 0));
            Direction given = given(facing, settings.getRotation(), settings.getMirror());
            if (given == facing) {
                return info;
            }
            CompoundTag nbt = info.nbt.copy();
            if (frame) {
                nbt.putByte("Facing", (byte) given.get3DDataValue());
            } else {
                nbt.putByte("facing", (byte) given.get2DDataValue());
            }
            return new StructureTemplate.StructureEntityInfo(info.pos, info.blockPos, nbt);
        }

        @Override
        public MapCodec<? extends StructureProcessor> codec() {
            return MapCodec.unit(this);                               // made in place, never written out
        }
    };

    /**
     * The facing to give a hanging thing saved facing {@code facing}, so that the game - turning by {@code rotation}, then
     * mirroring by {@code mirror} - leaves it facing as the blocks round it are (mirrored, then turned).
     */
    public static Direction given(Direction facing, Rotation rotation, Mirror mirror) {
        if (!facing.getAxis().isHorizontal() || mirror == Mirror.NONE || rotation == Rotation.NONE || rotation == Rotation.CLOCKWISE_180) {
            return facing;
        }
        Direction wanted = rotation.rotate(mirror.mirror(facing));
        return back(rotation).rotate(mirror.mirror(wanted));
    }

    /** As the game sets a hanging thing: turned, then mirrored. */
    public static Direction asTheGameSets(Direction facing, Rotation rotation, Mirror mirror) {
        return mirror.mirror(rotation.rotate(facing));
    }

    private static Rotation back(Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> rotation;
        };
    }

    private Hanging() {}
}
