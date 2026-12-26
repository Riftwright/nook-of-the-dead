package dev.nookofthedead.gametest;

import static dev.nookofthedead.gametest.ZwGameTests.check;
import static dev.nookofthedead.gametest.ZwGameTests.plain;
import static dev.nookofthedead.gametest.ZwGameTests.test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.nookofthedead.NookOfTheDead;
import dev.nookofthedead.entity.Grenade;
import dev.nookofthedead.entity.SmashMirrorGoal;
import dev.nookofthedead.infection.Infection;
import dev.nookofthedead.infection.SuppressantEffect;
import dev.nookofthedead.registry.ZwBlocks;
import dev.nookofthedead.registry.ZwEntities;
import dev.nookofthedead.registry.ZwItems;
import dev.nookofthedead.registry.ZwSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/** The mod's own sounds (ZwSounds): each whole, and heard where the user picked it - or nothing, where they wanted no sound. */
final class SoundTests {
    /** Where a test listens, on whose ground, and what it has heard there: our sounds by their names, others with their mod's. */
    private record Ear(Level level, AABB ground, List<String> heard) {}

    private static Ear ear;
    /** Our sounds the server has played since it started, whoever tried what: the ones no test hears are told at its end. */
    private static final Set<String> PLAYED = Collections.synchronizedSet(new TreeSet<>());

    static void register() {
        test("sounds_are_whole", SoundTests::whole);
        test("mutated_and_things_sound_as_picked", SoundTests::asPicked);
        test("no_sound_where_none_was_wanted", SoundTests::silent);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PlayLevelSoundEvent.AtPosition.class,
                event -> listen(event.getLevel(), event.getPosition(), event.getSound()));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PlayLevelSoundEvent.AtEntity.class,
                event -> listen(event.getLevel(), event.getEntity().position(), event.getSound()));
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> {
            Set<String> never = new TreeSet<>();
            ZwSounds.SOUND_EVENTS.getEntries().forEach(sound -> never.add(sound.getId().getPath()));
            never.removeAll(PLAYED);
            NookOfTheDead.LOGGER.info("Sounds of ours the server played in no test (the films' are a client's own): {}", never);
        });
    }

    private static void listen(Level level, Vec3 at, Holder<SoundEvent> sound) {
        if (level.isClientSide() || sound == null) {
            return;
        }
        Identifier id = sound.value().location();
        boolean ours = id.getNamespace().equals(NookOfTheDead.MODID);
        if (ours) {
            PLAYED.add(id.getPath());
        }
        Ear now = ear;
        if (now != null && now.level() == level && now.ground().contains(at)) {
            now.heard().add(ours ? id.getPath() : id.toString());
        }
    }

    /** {@code act} is heard as {@code sounds}, in that order, and as nothing else. */
    private static void sounds(GameTestHelper helper, String what, Runnable act, String... sounds) {
        List<String> heard = heard(helper, act);
        check(helper, heard.equals(List.of(sounds)), what + " is heard as " + List.of(sounds) + ": " + heard);
    }

    private static List<String> heard(GameTestHelper helper, Runnable act) {
        List<String> heard = new ArrayList<>();
        ear = new Ear(helper.getLevel(), helper.getBounds().inflate(1.0, 8.0, 1.0), heard);
        try {
            act.run();
        } finally {
            ear = null;
        }
        return heard;
    }

    /**
     * Every sound event is in sounds.json, and nothing else is; its subtitle is written, ours in English (the other languages
     * have every line English has: languages_are_whole), the game's in its own; its files are there and mono (a stereo one is
     * not placed where it plays); and it fades out at the range it is told over.
     */
    private static void whole(GameTestHelper helper) {
        JsonObject sounds = read("/assets/" + NookOfTheDead.MODID + "/sounds.json");
        JsonObject ours = read("/assets/" + NookOfTheDead.MODID + "/lang/en_us.json");
        var registered = ZwSounds.SOUND_EVENTS.getEntries();
        for (var holder : registered) {
            String name = holder.getId().getPath();
            check(helper, sounds.has(name), name + " is in sounds.json");
            JsonObject entry = sounds.getAsJsonObject(name);
            String subtitle = entry.has("subtitle") ? entry.get("subtitle").getAsString() : "";
            check(helper, subtitle.startsWith("subtitles." + NookOfTheDead.MODID + ".") ? ours.has(subtitle) : Language.getInstance().has(subtitle),
                    name + " has a subtitle that is written: " + subtitle);
            float range = holder.get().fixedRange().orElse(16.0F);
            for (JsonElement element : entry.getAsJsonArray("sounds")) {
                JsonObject sound = element.getAsJsonObject();
                Identifier file = Identifier.parse(sound.get("name").getAsString());
                if (file.getNamespace().equals(NookOfTheDead.MODID)) {      // the game's own files are its assets', not in its jar
                    int channels = channels("/assets/" + file.getNamespace() + "/sounds/" + file.getPath() + ".ogg");
                    check(helper, channels == 1, name + "'s file " + file + " is there and mono, has " + channels + " channels");
                }
                float fades = sound.has("attenuation_distance") ? sound.get("attenuation_distance").getAsFloat() : 16.0F;
                check(helper, fades == range, name + " is told over " + range + " blocks and fades out over " + fades);
            }
        }
        check(helper, sounds.size() == registered.size(), "sounds.json defines nothing that is not registered: " + sounds.size()
                + " entries, " + registered.size() + " sounds");
        helper.succeed();
    }

    /** What the server can be made to do in a test, each heard as picked. (A scream carries: alone in its batch, by its name.) */
    private static void asPicked(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = ZwGameTests.player(helper, GameType.SURVIVAL);
        player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(7, 1, 7))));
        try {
            asPicked(helper, level, player);
        } finally {
            ZwGameTests.leave(helper, player);                              // left in, they would keep the sleepers' test awake
        }
        helper.succeed();
    }

    private static void asPicked(GameTestHelper helper, ServerLevel level, ServerPlayer player) {
        voice(helper, player, ZwEntities.CAPITAL_CROW, "entity.capital_crow");
        voice(helper, player, ZwEntities.INFECTED_SCORPION, "entity.infected_scorpion");
        voice(helper, player, ZwEntities.MUTATED_HUSK, "entity.mutated_husk");

        var bloom = helper.spawn(ZwEntities.SEWER_BLOOM.get(), new BlockPos(2, 1, 2));
        sounds(helper, "a vine thrown", () -> bloom.grab(level, player), "entity.sewer_bloom.grab");
        bloom.setHealth(0.1F);
        // struck, it breathes out its spores two times in three, at the last blow too: their sway follows its end, or does not
        List<String> end = heard(helper, () -> bloom.hurtServer(level, level.damageSources().playerAttack(player), 100.0F));
        String death = "entity.sewer_bloom.death";
        check(helper, end.equals(List.of(death)) || end.equals(List.of(death, "minecraft:entity.creaking.sway")),
                "the Sewer Bloom's end is heard as its own, its spores after it or not: " + end);
        bloom.discard();

        var thin = plain(helper.spawn(ZwEntities.THIN_AIR_ZOMBIE.get(), new BlockPos(2, 1, 2)));
        sounds(helper, "a leap", () -> thin.leap(player, 5.0), "entity.mutated_zombie.groan");
        thin.discard();
        var screamer = plain(helper.spawn(ZwEntities.MUTATED_ZOMBIE.get(), new BlockPos(2, 1, 2)));
        sounds(helper, "a scream", () -> screamer.mind().scream(level, player), "entity.mutated_zombie.scream");
        screamer.discard();
        var golem = helper.spawn(ZwEntities.SENTRY_GOLEM.get(), new BlockPos(2, 1, 2));
        sounds(helper, "a bolt shot", () -> golem.performRangedAttack(player, 1.0F), "entity.sentry_golem.shoot");
        golem.discard();
        var remains = helper.spawn(ZwEntities.REMAINS.get(), new BlockPos(2, 1, 2));
        sounds(helper, "remains struck", () -> remains.hurtServer(level, level.damageSources().playerAttack(player), 1.0F), "entity.remains.break");
        remains.discard();

        Grenade grenade = new Grenade(level, player, new ItemStack(ZwItems.GRENADE.get()));
        grenade.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1))));
        sounds(helper, "a grenade's burst", () -> grenade.burst(level), "entity.grenade.explode");
        grenade.discard();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ZwItems.GRENADE.get()));
        sounds(helper, "a grenade thrown", () -> player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND), "entity.grenade.throw");
        level.getEntitiesOfClass(Grenade.class, helper.getBounds().inflate(4.0)).forEach(Grenade::discard);

        BlockPos glass = helper.absolutePos(new BlockPos(4, 1, 4));
        level.setBlockAndUpdate(glass, Blocks.GLASS.defaultBlockState());
        sounds(helper, "a mirror smashed", () -> SmashMirrorGoal.smash(level, glass, null), "block.if_mirror.smash");

        BlockPos console = helper.absolutePos(new BlockPos(4, 1, 4));
        level.setBlockAndUpdate(console, ZwBlocks.VACCINE.get().defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ZwItems.LAUNCH_KEY.get(), 5));
        var hit = new BlockHitResult(Vec3.atCenterOf(console), Direction.UP, console, false);
        Runnable key = () -> level.getBlockState(console).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
        for (int k = 1; k <= 3; k++) {
            sounds(helper, "key " + k, key, "block.vaccine.insert");
        }
        sounds(helper, "the last key", key, "block.vaccine.insert", "block.vaccine.ready");
    }

    /** One of {@code type} calling, struck and killed, heard as {@code name}'s own. */
    private static void voice(GameTestHelper helper, ServerPlayer player, Supplier<? extends EntityType<? extends Mob>> type, String name) {
        ServerLevel level = helper.getLevel();
        Mob mob = helper.spawn(type.get(), new BlockPos(2, 1, 2));
        mob.setNoAi(true);
        var blow = level.damageSources().playerAttack(player);
        List<String> called = new ArrayList<>();
        ear = new Ear(level, helper.getBounds().inflate(1.0, 8.0, 1.0), called);
        for (int k = 0; k < 60; k++) {                                      // a crow calls one time in three
            mob.playAmbientSound();
        }
        ear = null;
        check(helper, Set.copyOf(called).equals(Set.of(name + ".ambient")), name + " calls with its own voice: " + Set.copyOf(called));
        mob.setHealth(mob.getMaxHealth());
        sounds(helper, name + " struck", () -> mob.hurtServer(level, blow, 1.0F), name + ".hurt");
        mob.discard();
        Mob other = helper.spawn(type.get(), new BlockPos(2, 1, 2));          // another: one just struck takes no blow whole
        other.setHealth(0.5F);
        sounds(helper, name + " killed", () -> other.hurtServer(level, blow, 100.0F), name + ".death");
        other.discard();
    }

    /** Taking the plague makes no sound (the user, 2026-12-26: "音無くていい"), nor does a mutation put down ("いらない"). */
    private static void silent(GameTestHelper helper) {
        ServerPlayer player = ZwGameTests.player(helper, GameType.SURVIVAL);
        player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 1, 3))));
        try {
            sounds(helper, "the plague taken", () -> Infection.infect(player));
            check(helper, Infection.infected(player), "infected, for all that");
        } finally {
            ZwGameTests.leave(helper, player);
        }
        var zombie = plain(helper.spawn(ZwEntities.MUTATED_ZOMBIE.get(), new BlockPos(2, 1, 2)));
        sounds(helper, "a mutation put down", () -> {
            var after = SuppressantEffect.subdue(helper.getLevel(), zombie);
            check(helper, after != null, "an ordinary zombie in its place");
            after.discard();
        });
        helper.succeed();
    }

    /** The channels an Ogg Vorbis file has, from its identification header; -1 for no such file. */
    private static int channels(String path) {
        try (var in = SoundTests.class.getResourceAsStream(path)) {
            if (in == null) {
                return -1;
            }
            byte[] head = in.readNBytes(128);
            for (int i = 0; i + 11 < head.length; i++) {
                if (head[i] == 1 && new String(head, i + 1, 6, StandardCharsets.US_ASCII).equals("vorbis")) {
                    return head[i + 11];                                    // after the type, "vorbis" and four bytes of version
                }
            }
            return 0;
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + path, e);
        }
    }

    private static JsonObject read(String path) {
        try (var in = SoundTests.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("no " + path);
            }
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + path, e);
        }
    }

    private SoundTests() {}
}
