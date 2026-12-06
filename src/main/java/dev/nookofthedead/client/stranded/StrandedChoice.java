package dev.nookofthedead.client.stranded;

import dev.nookofthedead.Stranded;

/**
 * What the create-world screen's Nook of the Dead tab has chosen, for the world being made: off, with a chest of things
 * and the difficulty rising with the days at the usual pace, each time the screen is opened.
 */
public final class StrandedChoice {
    public static boolean on;
    public static Stranded.Kit kit = Stranded.Kit.CHEST;
    /** The difficulty rising with the days (else fixed: the game's own, as set). */
    public static boolean rising = true;
    /** How fast it rises, where it does: never {@link Stranded.Pace#NONE}. */
    public static Stranded.Pace pace = Stranded.Pace.NORMAL;

    /** A new screen: as it starts. */
    public static void reset() {
        on = false;
        kit = Stranded.Kit.CHEST;
        rising = true;
        pace = Stranded.Pace.NORMAL;
    }

    /** The world in {@code folder} is being made: told to the server about to start it (the same game's). */
    public static void submit(String folder) {
        Stranded.choose(on ? new Stranded.Choice(folder, kit, rising ? pace : Stranded.Pace.NONE) : null);
    }

    private StrandedChoice() {}
}
