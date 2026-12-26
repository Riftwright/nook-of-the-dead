package dev.nookofthedead.gametest;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import com.mojang.authlib.GameProfile;

import dev.nookofthedead.NookOfTheDead;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.GameTestHooks;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The add-on's headless tests ({@code .\tools\gradle.ps1 runGameTestServer}; the build fails if any does), by theme:
 * {@link TownTests} (the ground, the lots, the buildings and their markers) and {@link PlagueTests} (the runners, the
 * infection). Arena: {@code nookofthedead:arena}, Nookworks' own - 7 x 10 x 7, a stone floor at y 0, open above.
 */
public final class ZwGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, NookOfTheDead.MODID);
    private static final Map<String, Integer> TIMEOUTS = new HashMap<>();

    static {
        TownTests.register();
        PlagueTests.register();
        SiegeTests.register();
        SensesTests.register();
        RegionTests.register();
        RegionTests.underground();
        RegionTests.overgrowth();
        BossTests.register();
        ShelterTests.register();
        PropsTests.register();
        EndingTests.register();
        HardnessTests.register();
        HardnessTests.registerVandal();
        CatTests.register();
        SettingsScreenTests.register();
        CapitalTests.register();
        RegressionTests.register();
        CommandTests.register();
        PlayTests.register();
        EndingTests.registerLoopholes();
        ShelterTests.registerTraces();
        SettingsTests.register();
        SleepTests.register();
        LabTests.register();
        LootTests.register();
        StoryTests.register();
        InteriorTests.register();
        QuestTests.register();
        StrandedTests.register();
        SoundTests.register();
    }

    public static void register(IEventBus modEventBus) {
        if (!GameTestHooks.isGametestEnabled()) {
            return;
        }
        FUNCTIONS.register(modEventBus);
        modEventBus.addListener(ZwGameTests::onRegisterTests);
        Bench.register();
    }

    static void test(String name, Consumer<GameTestHelper> body) {
        FUNCTIONS.register(name, () -> body);
    }

    static void test(String name, int maxTicks, Consumer<GameTestHelper> body) {
        TIMEOUTS.put(name, maxTicks);
        test(name, body);
    }

    private static void onRegisterTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> shared = event.registerEnvironment(NookOfTheDead.id("default"));
        FUNCTIONS.getEntries().forEach(fn -> {
            ResourceKey<Consumer<GameTestHelper>> key = fn.key();
            String name = key.identifier().getPath();
            // the If and the runners' chases each run alone: the If is the server's, and a runner sees far past its arena (and a
            // bell, a scream or a grenade carries far past it: runner_, and runners_round: the stone hut's clears 31 blocks square
            // and wiped whatever test stood beside it); the refuge's machine room, set down whole: lab_;
            // its workshop's row of machines, fifteen long where the next arena begins at twelve
            Holder<TestEnvironmentDefinition<?>> batch = name.startsWith("if_") || name.startsWith("runner_") || name.startsWith("runners_round") || name.startsWith("mutated_") || name.startsWith("lab_")
                    || name.equals("the_refuge_workshop_is_wired")
                    ? event.registerEnvironment(NookOfTheDead.id(name)) : shared;
            event.registerTest(key.identifier(), new FunctionGameTestInstance(key,
                    new TestData<>(batch, NookOfTheDead.id("arena"), TIMEOUTS.getOrDefault(name, 100), 0, true)));
        });
    }

    /** {@code zombie} with the plain traits (the common pace, sight and breaking), so a test does not hang on a roll. */
    static <T extends net.minecraft.world.entity.monster.zombie.Zombie> T plain(T zombie) {
        dev.nookofthedead.entity.Mind mind = dev.nookofthedead.entity.Mind.of(zombie);
        if (mind != null) {
            mind.set(dev.nookofthedead.entity.Traits.PLAIN);
        }
        return zombie;
    }

    /**
     * The ticks a test waits that wants light worked out. Light is worked out on a thread of its own, behind what the If's
     * chunks being made have queued there, while the test server runs its ticks as fast as it can: six hundred of them were
     * gone in a second, and a shut room still read sky 15 and lamp 0 (one run in three on a busy machine, 2026-12-14 and
     * 12-22). A test that has its light succeeds at once, so the many cost nothing.
     */
    static final int LIGHT = 12000;

    /**
     * Every hundredth tick, the glowstone at {@code lamp} and the stone roof over it ({@code from}..{@code to} both ways, at
     * {@code top}) taken up and laid again, to have their light looked at again (2026-12-14).
     */
    static void layAgain(GameTestHelper helper, net.minecraft.core.BlockPos lamp, int from, int to, int top) {
        if (helper.getTick() % 100 != 99) {
            return;
        }
        for (boolean back : new boolean[] {false, true}) {
            for (int x = from; x <= to; x++) {
                for (int z = from; z <= to; z++) {
                    helper.setBlock(new net.minecraft.core.BlockPos(x, top, z), back ? net.minecraft.world.level.block.Blocks.STONE : net.minecraft.world.level.block.Blocks.AIR);
                }
            }
            helper.setBlock(lamp, back ? net.minecraft.world.level.block.Blocks.GLOWSTONE : net.minecraft.world.level.block.Blocks.AIR);
        }
    }

    static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            throw helper.assertionException(Component.literal(message));
        }
    }

    /** A player in the test's level, in {@code mode}, taken out again when the test ends (as Nookworks' MockPlayers). */
    static ServerPlayer player(GameTestHelper helper, GameType mode) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(mode);
        return player;
    }

    static void leave(GameTestHelper helper, ServerPlayer player) {
        MinecraftServer server = helper.getLevel().getServer();
        if (server.getPlayerList().getPlayer(player.getUUID()) == player) {
            server.getPlayerList().remove(player);
        }
    }

    private ZwGameTests() {}
}
