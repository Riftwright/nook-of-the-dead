package dev.nookofthedead;

import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nookofthedead.ending.Cure;
import dev.nookofthedead.entity.Hardness;
import dev.nookofthedead.registry.ZwEffects;
import dev.nookofthedead.world.Rooftops;
import dev.nookworks.ifworld.IfGates;
import dev.nookworks.ifworld.IfLevel;
import dev.nookworks.ifworld.IfMirrorBlock;
import dev.nookworks.ifworld.IfMirrors;
import dev.nookworks.ifworld.IfTravel;
import dev.nookworks.ifworld.IfWorld;
import dev.nookworks.travel.DaemonTravel;
import dev.nookworks.registry.ModTravel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Stranded in the If (the user, 2026-11-30: "ゾンビの世界から始まる。イフの建物の屋根の上とかにスポーンする。時間経過で難易度
 * 上がる。クリア（ワクチン散布）しないと、オーバーワールドに行けない。最低限の物資をもって始まる"), a mode of its own, chosen
 * on the create-world screen's own tab ({@code client/StrandedTab}): not where one starts, but other rules.
 * <ul>
 * <li>The If is rolled for the world as it is made, and everyone starts on a last holdout's roof camp in the fallen town,
 * a tall one ({@link Rooftops#startCamp})
 * (the same one for all). No mirror home stands there, nor is carried in: it is set down on that roof once the vaccine
 * is out.
 * <li>Nothing crosses out of the If - the mirror, a door, a pearl - until the vaccine has been let go over it once; then
 * the mirror shows the other side, and stays open.
 * <li>Death does not take one home: a bed in the If sets the respawn point, and without one, the roof camp.
 * <li>The dead grow with the days ({@link #hardness}), where the world chose so: about Easy for three days, Normal by the
 * sixth, Hard by the tenth, and on, slowly, past it. Otherwise the game's difficulty holds.
 * <li>The bare things to start with - three suppressants, bread, a worn sword, torches, and a handgun with rounds when
 * Nook Arms is there (the user: "arms入ってるときは、最初から銃持たせてもいいかな") - in a chest by the camp, or none.
 * </ul>
 * Kept with the world ({@link #TYPE}); a world without it is the game as it always was. Its file's being there is what
 * the world list shows the mode by.
 */
@EventBusSubscriber(modid = NookOfTheDead.MODID)
public final class Stranded extends SavedData {
    /** The things to start with: none, or in a chest by the camp (the user, 2026-12-06: "オフ（物資ナシ）／チェストで支給"). */
    public enum Kit implements StringRepresentable {
        NONE, CHEST;

        // read leniently: a world made while the things could be had in hand ("hand") was given them already
        public static final Codec<Kit> CODEC = Codec.STRING.xmap(name -> name.equals("none") ? NONE : CHEST, Kit::getSerializedName);

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /**
     * How fast the dead grow: the days stretched by {@code stretch}; or not at all, the game's difficulty as it is set (the
     * user, 2026-12-06: "なし（進行しない（常に最初に選んだ難易度設定で固定））／変動（おそい、ふつう、はやい）").
     */
    public enum Pace implements StringRepresentable {
        NONE(0), SLOW(1.5), NORMAL(1.0), FAST(0.6);

        public static final Codec<Pace> CODEC = StringRepresentable.fromEnum(Pace::values);
        public final double stretch;

        Pace(double stretch) {
            this.stretch = stretch;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** What the create-world screen asked for, for the world in {@code folder}. */
    public record Choice(String folder, Kit kit, Pace pace) {}

    private static final Codec<Stranded> CODEC = RecordCodecBuilder.create(i -> i.group(
            Kit.CODEC.optionalFieldOf("kit", Kit.CHEST).forGetter(s -> s.kit),
            Pace.CODEC.optionalFieldOf("pace", Pace.NORMAL).forGetter(s -> s.pace),
            BlockPos.CODEC.optionalFieldOf("start").forGetter(s -> Optional.ofNullable(s.start)),
            Codec.LONG.optionalFieldOf("start_time", 0L).forGetter(s -> s.startTime),
            Codec.BOOL.optionalFieldOf("chest_set", false).forGetter(s -> s.chestSet),
            Codec.BOOL.optionalFieldOf("opened", false).forGetter(s -> s.opened),
            Codec.INT.optionalFieldOf("stage", 0).forGetter(s -> s.stage),
            Codec.BOOL.optionalFieldOf("way_home").forGetter(s -> Optional.of(s.wayHome))).apply(i, Stranded::new));
    public static final SavedDataType<Stranded> TYPE = new SavedDataType<>(NookOfTheDead.id("stranded"), () -> new Stranded(Kit.CHEST, Pace.NORMAL),
            CODEC);
    /** The file it is kept in, under the world's folder: the world list reads the mode from its being there. */
    public static final String FILE = "data/" + NookOfTheDead.MODID + "/stranded.dat";

    /** Whether a player has been brought in and given their things: kept through death, so once. */
    public static final Supplier<AttachmentType<Boolean>> BROUGHT = dev.nookofthedead.infection.Infection.ATTACHMENT_TYPES.register("stranded_brought",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("brought"), b -> b).copyOnDeath().build());

    /** Set by the create-world screen as the world is made (the integrated server's, in the same game), taken as it starts. */
    private static volatile @Nullable Choice pending;
    /** A test's, for the length of its step ({@link #trying}). */
    private static @Nullable Stranded trying;
    /** The running server's, when its world is in this mode. */
    private static @Nullable Stranded current;

    private final Kit kit;
    private final Pace pace;
    private @Nullable BlockPos start;
    /** The If's clock (ticks) when the start was set: the days are counted from it. */
    private long startTime;
    private boolean chestSet;
    /** Whether the way home has been told to be open. */
    private boolean opened;
    /** Of the stages the dead have grown to, the last told ({@link #stage(double)}). */
    private int stage;
    /** Whether the way home has been seen to ({@link #wayHome}): once, so a mirror broken since stays broken. */
    private boolean wayHome;
    /** When it is tried again (the If's game time), where it could not be set down; and whether that has been logged. */
    private long wayHomeAgain;
    private boolean wayHomeTold;

    private Stranded(Kit kit, Pace pace) {
        this(kit, pace, Optional.empty(), 0L, false, false, 0, Optional.of(false));
    }

    private Stranded(Kit kit, Pace pace, Optional<BlockPos> start, long startTime, boolean chestSet, boolean opened, int stage,
            Optional<Boolean> wayHome) {
        this.kit = kit;
        this.pace = pace;
        this.start = start.orElse(null);
        this.startTime = startTime;
        this.chestSet = chestSet;
        this.opened = opened;
        this.stage = stage;
        this.wayHome = wayHome.orElse(opened);             // a world from before this was kept: seen to as it was opened
    }

    /**
     * Another If laid where the first was (an operator's reset, {@link IfAge}): all that was of the old ground goes, and the mode
     * begins in the new one as in a new world, its camp found, its chest set, its days counted afresh. What each player has
     * been given in hand is not given again ({@link #BROUGHT}).
     */
    public void anew() {
        this.start = null;
        this.startTime = 0L;
        this.chestSet = false;
        this.opened = false;
        this.stage = 0;
        this.wayHome = false;
        this.wayHomeAgain = 0L;
        this.wayHomeTold = false;
        this.setDirty();
    }

    public Kit kit() {
        return this.kit;
    }

    public Pace pace() {
        return this.pace;
    }

    public @Nullable BlockPos start() {
        return this.start;
    }

    // ---- the mode, as the server knows it

    /** For the create-world screen: the world it is making, in this mode. */
    public static void choose(@Nullable Choice choice) {
        pending = choice;
    }

    /** The world's, if it is in this mode. */
    public static @Nullable Stranded of(MinecraftServer server) {
        return trying != null ? trying : server.getDataStorage().get(TYPE);
    }

    /** Whether {@code server}'s world is in this mode. */
    public static boolean on(MinecraftServer server) {
        return of(server) != null;
    }

    /** Whether the way out of the If is shut: in this mode, the vaccine never yet let go over it. */
    public static boolean locked(MinecraftServer server) {
        return on(server) && !Cure.released(server);
    }

    /** Puts {@code server}'s world in this mode (a new world's, or a test's). */
    public static Stranded begin(MinecraftServer server, Kit kit, Pace pace) {
        Stranded data = new Stranded(kit, pace);
        data.setDirty();
        server.getDataStorage().set(TYPE, data);
        current = data;
        return data;
    }

    /**
     * For tests: the server in this mode until {@link #doneTrying}, kept nowhere - begun and done within one test's own
     * step, so that no other test sees it.
     */
    public static Stranded trying(Kit kit, Pace pace, BlockPos start, long startTime) {
        Stranded data = new Stranded(kit, pace, Optional.of(start), startTime, true, false, 0, Optional.of(false));
        trying = data;
        current = data;
        return data;
    }

    /** For tests: out of the mode again. */
    public static void doneTrying(MinecraftServer server) {
        trying = null;
        current = server.getDataStorage().get(TYPE);
    }

    @SubscribeEvent
    static void onStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        Choice choice = pending;
        pending = null;
        if (choice != null && of(server) == null && !IfWorld.get(server).rolled()
                && choice.folder().equals(folder(server))) {
            begin(server, choice.kit(), choice.pace());
            NookOfTheDead.LOGGER.info("A new world, stranded in the If ({} kit, {} pace)", choice.kit(), choice.pace());
        }
        current = of(server);
    }

    @SubscribeEvent
    static void onStopped(ServerStoppedEvent event) {
        current = null;
    }

    /** The name of {@code server}'s world folder. */
    static String folder(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString();
    }

    // ---- the start

    /** The If, rolled for the world if it is not yet, and made. */
    static @Nullable ServerLevel theIf(MinecraftServer server) {
        IfWorld world = IfWorld.get(server);
        if (!world.rolled()) {
            var random = server.overworld().getRandom();
            while (!world.rolled()) {
                world.addThrow(1 + random.nextInt(6));
            }
        }
        return IfLevel.open(server);
    }

    /**
     * Where everyone starts: the roof camp nearest the If's middle, and the chest of things if the world asked for one -
     * both once, the first time anyone is brought in.
     */
    public @Nullable BlockPos start(ServerLevel level) {
        if (this.start == null) {
            BlockPos camp = Rooftops.startCamp(level, 0, 0, 24);
            if (camp == null) {
                level.getChunk(0, 0);
                camp = new BlockPos(0, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0), 0);
            }
            this.start = camp;
            this.startTime = level.getDefaultClockTime();
            this.setDirty();
            if (this.kit == Kit.CHEST) {
                BlockPos at = chestSpot(level, camp);
                if (at != null) {
                    level.setBlockAndUpdate(at, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
                    if (level.getBlockEntity(at) instanceof ChestBlockEntity chest) {
                        int slot = 0;
                        for (ItemStack stack : things()) {
                            chest.setItem(slot++, stack);
                        }
                    }
                    this.chestSet = true;
                }
            }
        }
        return this.start;
    }

    /**
     * The way home, set down on the roof everyone started on once the vaccine is out (the user, 2026-11-30: "スタート時に
     * 鏡持ってるのは変でしょ。外して"): none stands before, nor is carried in. Not if the If has a mirror of its own standing, nor
     * where nobody has started. False if it should stand and there was no place for it.
     */
    public static boolean wayHome(ServerLevel level, @Nullable BlockPos start) {
        if (start == null || IfMirrors.standing(level) != null) {
            return true;
        }
        level.getChunk(start);
        BlockPos mirror = DaemonTravel.setDown(level, start, true, Stranded::mirror);
        if (mirror == null) {
            return false;
        }
        IfMirrors.placed(level, mirror);
        return true;
    }

    /** Sees to the {@link #wayHome way home}, once; where there is no place for it now, again a minute later. */
    private void seeToWayHome(@Nullable ServerLevel level) {
        if (this.wayHome || level == null || level.getGameTime() < this.wayHomeAgain) {
            return;
        }
        if (wayHome(level, this.start)) {
            this.wayHome = true;
            this.setDirty();
        } else {
            this.wayHomeAgain = level.getGameTime() + 1200;
            if (!this.wayHomeTold) {
                this.wayHomeTold = true;
                NookOfTheDead.LOGGER.warn("No place for the mirror home in the If by the start at {}: tried again each minute", this.start);
            }
        }
    }

    private static void mirror(ServerLevel level, BlockPos pos, Direction out) {
        BlockState lower = ModTravel.IF_MIRROR.get().defaultBlockState().setValue(IfMirrorBlock.FACING, out)
                .setValue(IfMirrorBlock.HALF, DoubleBlockHalf.LOWER);
        DaemonTravel.setTwoHigh(level, pos, lower, lower.setValue(IfMirrorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /**
     * A free cell by {@code camp} for the chest, on something solid: on the camp's own floor if there is one, never up on its
     * barrel, and never where its keeper sits (the night review, 2026-12-22; the user: "空のますにおくように").
     */
    public static @Nullable BlockPos chestSpot(ServerLevel level, BlockPos camp) {
        BlockPos keeper = Rooftops.keeper(level, camp);
        for (int up : new int[] {0, -1, 1}) {
            for (int r = 1; r <= 3; r++) {
                for (BlockPos at : BlockPos.betweenClosed(camp.offset(-r, up, -r), camp.offset(r, up, r))) {
                    if (Math.max(Math.abs(at.getX() - camp.getX()), Math.abs(at.getZ() - camp.getZ())) == r && !at.equals(keeper)
                            && level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir()
                            && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)
                            && level.getBlockEntity(at.below()) == null && !level.getBlockState(at.below()).is(ModTravel.IF_MIRROR.get())) {
                        return at.immutable();
                    }
                }
            }
        }
        return null;
    }

    /** The things to start with: the bare ones, and a gun when Nook Arms is there. */
    public static java.util.List<ItemStack> things() {
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (int k = 0; k < 3; k++) {
            out.add(ZwEffects.bottle(Items.POTION));
        }
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.set(DataComponents.DAMAGE, sword.getMaxDamage() / 2);
        out.add(sword);
        out.add(new ItemStack(Items.BREAD, 8));
        out.add(new ItemStack(Items.TORCH, 16));
        if (ModList.get().isLoaded("nookarms")) {
            arms("handgun", 1).ifPresent(out::add);
            arms("handgun_rounds", 24).ifPresent(out::add);
        }
        return out;
    }

    private static Optional<ItemStack> arms(String name, int count) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("nookarms", name))
                .filter(item -> item != Items.AIR).map((Item item) -> new ItemStack(item, count));
    }

    /** Brings {@code player} in: to the start, and their things (in hand, or the chest's if they are the first). */
    public static void bring(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        Stranded data = of(server);
        if (data == null || IfWorld.get(server).resetPending()) {
            return;                                        // the If goes at the next start: nobody is brought in to be left there
        }
        ServerLevel level = theIf(server);
        if (level == null) {
            return;
        }
        boolean chestWasSet = data.chestSet;
        BlockPos start = data.start(level);
        if (start == null) {
            return;
        }
        toStart(player, level, start);
        if (player.level() != level) {
            return;                                        // the trip refused (another mod's say): tried again, nothing given yet
        }
        if (!player.getData(BROUGHT)) {
            player.setData(BROUGHT, true);
            // the chest's are the first one's; one who comes after (or where no chest could stand) has them in hand
            if (data.kit == Kit.CHEST && (chestWasSet || !data.chestSet)) {
                for (ItemStack stack : things()) {
                    if (!player.getInventory().add(stack) && !stack.isEmpty()) {
                        player.spawnAtLocation(player.level(), stack);
                    }
                }
            }
        }
    }

    private static void toStart(ServerPlayer player, ServerLevel level, BlockPos start) {
        BlockPos at = footing(level, start);
        IfGates.passing(() -> player.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.<Relative>of(),
                player.getYRot(), 0, true));
    }

    /**
     * Where one brought to {@code start} is set down: there, while there is room and something to stand on; once its roof has
     * been broken or built over, the nearest place on that roof that has both, or else the nearest under the sky round it, down
     * to the street. (It was the start whatever had become of it: with no bed one fell from there, or choked, death after death -
     * the review, 2026-12-26.)
     */
    public static BlockPos footing(ServerLevel level, BlockPos start) {
        level.getChunk(start);
        if (stands(level, start, false)) {
            return start;
        }
        // the roof's own level first: its barrels and the like, a step up, can stand over the very hole
        for (int up : new int[] {0, -1, 1}) {
            for (BlockPos column : BlockPos.spiralAround(start, 8, Direction.EAST, Direction.SOUTH)) {
                BlockPos at = new BlockPos(column.getX(), start.getY() + up, column.getZ());
                if (stands(level, at, true)) {
                    return at;
                }
            }
        }
        for (BlockPos column : BlockPos.spiralAround(start, 24, Direction.EAST, Direction.SOUTH)) {
            level.getChunk(column);                        // its height is read: an unloaded chunk's reads as the world's floor
            BlockPos at = new BlockPos(column.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()),
                    column.getZ());
            if (stands(level, at, true)) {
                return at;
            }
        }
        return start;
    }

    /** Whether one can stand at {@code at}: room, no fire or the like in it or under it, and a floor - a {@code whole} one, or any. */
    private static boolean stands(ServerLevel level, BlockPos at, boolean whole) {
        BlockPos under = at.below();
        BlockState floor = level.getBlockState(under);
        return (whole ? floor.isFaceSturdy(level, under, Direction.UP) : !floor.getCollisionShape(level, under).isEmpty())
                && Rooftops.free(level, at) && !EntityTypes.PLAYER.isBlockDangerous(floor) && !EntityTypes.PLAYER.isBlockDangerous(level.getBlockState(at));
    }

    /**
     * Where a death takes {@code player} in this mode, without a bed in the If: the start. Null when it is not shut, or while the If
     * waits to be reset (nobody is let in then).
     */
    public static @Nullable TeleportTransition respawn(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        Stranded data = of(server);
        if (data == null || Cure.released(server) || IfWorld.get(server).resetPending()) {
            return null;
        }
        ServerLevel level = theIf(server);
        BlockPos start = level == null ? null : data.start(level);
        if (start == null) {
            return null;
        }
        return new TeleportTransition(level, Vec3.atBottomCenterOf(footing(level, start)), Vec3.ZERO, player.getYRot(), 0, TeleportTransition.DO_NOTHING);
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && on(player.level().getServer()) && !player.getData(BROUGHT)) {
            bring(player);
        }
    }

    /** Out of the If while it is shut (by whatever way): back to the start. Once a second, with the stages and the way home told. */
    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0 || current == null) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        Stranded data = of(server);
        if (data == null) {
            return;
        }
        if (IfWorld.get(server).resetPending()) {
            // an operator's reset, to be carried out at the next start: Nookworks sends home whoever is in the If, before it notes the
            // reset, while the way out is still shut to them. Now it is noted, and they go (the review, 2026-12-26: they stayed, and
            // whoever was out was brought back in)
            if (locked(server) && NookOfTheDead.fallen(player.level()) && player.isAlive() && !player.isSpectator() && !player.isCreative()) {
                IfTravel.sendHome(player);
            }
            return;
        }
        if (Cure.released(server)) {
            data.seeToWayHome(server.getLevel(IfWorld.KEY));
            if (!data.opened) {
                data.opened = true;
                data.setDirty();
                for (ServerPlayer one : server.getPlayerList().getPlayers()) {
                    one.sendSystemMessage(Component.translatable("message.nookofthedead.stranded.opened").withStyle(ChatFormatting.AQUA));
                    one.level().playSound(null, one.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 0.8F);
                }
            }
            return;
        }
        if (!player.isAlive() || player.isSpectator() || player.isCreative()) {
            return;
        }
        if (!NookOfTheDead.fallen(player.level())) {
            bring(player);
            return;
        }
        // nor on Peaceful, where there are none to have grown: told once the difficulty is set back
        int stage = data.pace == Pace.NONE || player.level().getDifficulty() == Difficulty.PEACEFUL ? 0 : stage(days(data, player.level()));
        if (stage > data.stage) {
            data.stage = stage;
            data.setDirty();
            for (ServerPlayer one : player.level().players()) {
                one.sendOverlayMessage(Component.translatable("message.nookofthedead.stranded.worse").withStyle(ChatFormatting.DARK_RED));
            }
        }
    }

    /**
     * Nothing out of the If while it is shut: the mirror, the door, a pearl, a command. Creative and spectator pass, and everyone
     * while it waits to be reset.
     */
    @SubscribeEvent
    static void onTravel(EntityTravelToDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level().dimension().equals(IfWorld.KEY)
                && !event.getDimension().equals(IfWorld.KEY) && !player.isCreative() && !player.isSpectator()
                && locked(player.level().getServer()) && !IfWorld.get(player.level().getServer()).resetPending()) {
            event.setCanceled(true);
            player.sendOverlayMessage(Component.translatable("message.nookofthedead.stranded.sealed").withStyle(ChatFormatting.GRAY));
        }
    }

    // ---- the dead, growing with the days

    /**
     * The days at which the dead are told to have grown: the third, sixth and tenth, and every fifth after, to the thirtieth: past it
     * they grow no more ({@link #at}; it was still told each fifth day - the review, 2026-12-26).
     */
    public static int stage(double days) {
        if (days < 3) {
            return 0;
        }
        if (days < 6) {
            return 1;
        }
        if (days < 10) {
            return 2;
        }
        return 3 + (int) ((Math.min(days, 30) - 10) / 5);
    }

    /** The days since the start, as the world's pace stretches them. */
    static double days(Stranded data, Level level) {
        return Math.max(0, level.getDefaultClockTime() - data.startTime) / 24000.0 / data.pace.stretch;
    }

    /**
     * How hard the fallen world is in this mode, for {@link Hardness#of}: by the days, not the game's difficulty (Peaceful
     * aside). Null where it is not this mode's: another world, a client, the overworld, a world not yet started.
     */
    public static @Nullable Hardness hardness(Level level) {
        Stranded data = current;
        if (data == null || data.pace == Pace.NONE || data.start == null || !(level instanceof ServerLevel) || !NookOfTheDead.fallen(level)
                || level.getDifficulty() == Difficulty.PEACEFUL) {
            return null;
        }
        return at(days(data, level));
    }

    /** How hard the dead are {@code days} in. */
    public static Hardness at(double days) {
        if (days < 3) {
            return Hardness.EASY;
        }
        if (days < 6) {
            return Hardness.between(Hardness.EASY, Hardness.NORMAL, (days - 3) / 3);
        }
        if (days < 10) {
            return Hardness.between(Hardness.NORMAL, Hardness.HARD, (days - 6) / 4);
        }
        return Hardness.HARD.past(Math.min(0.6, (days - 10) * 0.03));
    }
}
