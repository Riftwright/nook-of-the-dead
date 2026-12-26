package dev.nookofthedead.registry;

import dev.nookofthedead.NookOfTheDead;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The mod's own sounds, each picked by the user by ear (2026-12-26): the files and assets/nookofthedead/sounds.json are
 * written by tools/sounds/picked.py. One heard further than sixteen blocks has its range said here, for whom the server tells,
 * and in sounds.json, for how it fades with the distance - one number, so it is played at a volume of 1 or less: louder, the
 * client would stretch it past what the server tells.
 */
public final class ZwSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS = DeferredRegister.create(Registries.SOUND_EVENT, NookOfTheDead.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> CROW_AMBIENT = near("entity.capital_crow.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROW_HURT = near("entity.capital_crow.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROW_DEATH = near("entity.capital_crow.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCORPION_AMBIENT = near("entity.infected_scorpion.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCORPION_HURT = near("entity.infected_scorpion.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCORPION_DEATH = near("entity.infected_scorpion.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCORPION_STEP = near("entity.infected_scorpion.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> HUSK_AMBIENT = near("entity.mutated_husk.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> HUSK_HURT = near("entity.mutated_husk.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> HUSK_DEATH = near("entity.mutated_husk.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> HUSK_STEP = near("entity.mutated_husk.step");
    /** Any of the mutated that has seen someone, one of the capital's leaping, and one who is about to turn. */
    public static final DeferredHolder<SoundEvent, SoundEvent> ZOMBIE_GROAN = far("entity.mutated_zombie.groan", 24);
    /** As far as it calls them from ({@link dev.nookofthedead.entity.Mind#SCREAM_REACH}). */
    public static final DeferredHolder<SoundEvent, SoundEvent> ZOMBIE_SCREAM = far("entity.mutated_zombie.scream", 48);
    public static final DeferredHolder<SoundEvent, SoundEvent> REMAINS_BREAK = near("entity.remains.break");
    public static final DeferredHolder<SoundEvent, SoundEvent> SENTRY_SHOOT = near("entity.sentry_golem.shoot");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLOOM_OPEN = far("entity.sewer_bloom.open", 20);
    public static final DeferredHolder<SoundEvent, SoundEvent> BLOOM_LASH = near("entity.sewer_bloom.lash");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLOOM_GRAB = near("entity.sewer_bloom.grab");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLOOM_DEATH = near("entity.sewer_bloom.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> VANDAL_ROAR = far("entity.vandal.roar", 48);
    public static final DeferredHolder<SoundEvent, SoundEvent> VANDAL_WIND_UP = far("entity.vandal.wind_up", 48);
    public static final DeferredHolder<SoundEvent, SoundEvent> VANDAL_CHARGE = far("entity.vandal.charge", 32);
    public static final DeferredHolder<SoundEvent, SoundEvent> VANDAL_BATTER = far("entity.vandal.batter", 32);
    public static final DeferredHolder<SoundEvent, SoundEvent> VANDAL_CRASH = far("entity.vandal.crash", 32);
    public static final DeferredHolder<SoundEvent, SoundEvent> VANDAL_BREAK_WALL = far("entity.vandal.break_wall", 20);

    public static final DeferredHolder<SoundEvent, SoundEvent> GRENADE_THROW = near("entity.grenade.throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRENADE_EXPLODE = far("entity.grenade.explode", 64);
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRROR_POUND = near("block.if_mirror.pound");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIRROR_SMASH = far("block.if_mirror.smash", 32);
    public static final DeferredHolder<SoundEvent, SoundEvent> VACCINE_INSERT = near("block.vaccine.insert");
    public static final DeferredHolder<SoundEvent, SoundEvent> VACCINE_READY = near("block.vaccine.ready");
    public static final DeferredHolder<SoundEvent, SoundEvent> VACCINE_BEEP = near("block.vaccine.beep");
    public static final DeferredHolder<SoundEvent, SoundEvent> VACCINE_START = far("block.vaccine.start", 48);
    public static final DeferredHolder<SoundEvent, SoundEvent> VACCINE_STOP = far("block.vaccine.stop", 32);
    public static final DeferredHolder<SoundEvent, SoundEvent> REFUGE_DOOR_OPEN = far("block.refuge_door.open", 48);
    public static final DeferredHolder<SoundEvent, SoundEvent> MAP_UNFOLD = near("item.scrawled_map.unfold");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOWSING_INSTITUTE = near("item.dowsing_rod.institute");

    // the films' ({@link dev.nookofthedead.client.FilmCamera}): far, for what lies about the town is far from its camera
    public static final DeferredHolder<SoundEvent, SoundEvent> FILM_WIND = far("film.wind", 32);
    public static final DeferredHolder<SoundEvent, SoundEvent> FILM_GUST = near("film.gust");
    public static final DeferredHolder<SoundEvent, SoundEvent> FILM_DREAD = near("film.dread");
    public static final DeferredHolder<SoundEvent, SoundEvent> FILM_BELL = far("film.bell", 192);
    public static final DeferredHolder<SoundEvent, SoundEvent> FILM_RING = near("film.ring");
    public static final DeferredHolder<SoundEvent, SoundEvent> FILM_DOOR = far("film.door", 128);
    public static final DeferredHolder<SoundEvent, SoundEvent> FILM_GLASS = far("film.glass", 128);
    public static final DeferredHolder<SoundEvent, SoundEvent> FILM_SCREAM = far("film.scream", 128);
    public static final DeferredHolder<SoundEvent, SoundEvent> FILM_GROAN = far("film.groan", 96);
    public static final DeferredHolder<SoundEvent, SoundEvent> FILM_FIRE = far("film.fire", 64);

    private static DeferredHolder<SoundEvent, SoundEvent> near(String name) {
        Identifier id = NookOfTheDead.id(name);
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }

    private static DeferredHolder<SoundEvent, SoundEvent> far(String name, int blocks) {
        Identifier id = NookOfTheDead.id(name);
        return SOUND_EVENTS.register(name, () -> SoundEvent.createFixedRangeEvent(id, blocks));
    }

    private ZwSounds() {
    }
}
