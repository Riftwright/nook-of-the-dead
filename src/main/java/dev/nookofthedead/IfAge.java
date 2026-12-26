package dev.nookofthedead;

import com.mojang.serialization.Codec;

import dev.nookofthedead.ending.Cure;
import dev.nookofthedead.ending.LostKeys;
import dev.nookofthedead.world.Refuge;
import dev.nookofthedead.world.VandalKeeper;
import dev.nookworks.ifworld.IfWorld;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

/**
 * Which If this world's notes are of, by Nookworks' count of its resets ({@link IfWorld#generation}). An operator's reset lays
 * a new If at the next start; the notes were kept by the If's number, which the next one may be rolled again, and those of
 * {@link Stranded} by nothing: its start was a place in the old town (the review, 2026-12-26). So once a reset has been
 * carried out, all that was of the old If goes. What the players have - their things, what they have been given and have done -
 * is theirs, and stays.
 */
@EventBusSubscriber(modid = NookOfTheDead.MODID)
public final class IfAge extends SavedData {
    private static final Codec<IfAge> CODEC = Codec.INT.fieldOf("generation").xmap(IfAge::new, a -> a.generation).codec();
    public static final SavedDataType<IfAge> TYPE = new SavedDataType<>(NookOfTheDead.id("if_age"), () -> new IfAge(0), CODEC);

    private int generation;

    private IfAge(int generation) {
        this.generation = generation;
    }

    /** Before Nookworks carries out a reset that waits: a world from before this was kept has its notes of the If it has now. */
    @SubscribeEvent
    static void onStarting(ServerStartingEvent event) {
        MinecraftServer server = event.getServer();
        if (server.getDataStorage().get(TYPE) == null) {
            note(server, IfWorld.get(server).generation());
        }
    }

    /** After Nookworks has carried it out (at the same event, as a mod this one is loaded after, and before the low ones). */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onStarted(ServerStartedEvent event) {
        look(event.getServer());
    }

    /** Notes the world's as of the If of {@code generation}. Public for tests (as of one that is no more). */
    public static void note(MinecraftServer server, int generation) {
        IfAge age = new IfAge(generation);
        age.setDirty();
        server.getDataStorage().set(TYPE, age);
    }

    /** Forgets what is kept of an If that is no more, if this is another. Whether it was. Public for tests. */
    public static boolean look(MinecraftServer server) {
        IfAge age = server.getDataStorage().get(TYPE);
        int now = IfWorld.get(server).generation();
        if (age != null && age.generation == now) {
            return false;
        }
        note(server, now);
        if (age == null) {
            return false;                                  // nothing to tell by: they are taken for this one's
        }
        Cure.forget(server);
        LostKeys.forget(server);
        VandalKeeper.forget(server);
        Refuge.forget(server);
        Stranded stranded = Stranded.of(server);
        if (stranded != null) {
            stranded.anew();
        }
        NookOfTheDead.LOGGER.info("The If was reset: what was kept of the old one is forgotten{}", stranded != null ? ", and all start in the new one" : "");
        return true;
    }
}
