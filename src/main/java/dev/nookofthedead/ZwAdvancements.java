package dev.nookofthedead;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * The fallen world's advancement tab ({@code data/nookofthedead/advancement/}, off {@code nookofthedead:root}; the user,
 * 2026-10-15: "進捗タブはぜひ作って"): vanilla's tone, a short title and one line of what to do. Those vanilla has no trigger
 * for hold one criterion, {@code awarded}, of {@code minecraft:impossible}, given here.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = NookOfTheDead.MODID)
public final class ZwAdvancements {
    /** {@code player} given advancement {@code nookofthedead:<name>}, if not already. */
    public static void award(ServerPlayer player, String name) {
        AdvancementHolder advancement = player.level().getServer().getAdvancements().get(NookOfTheDead.id(name));
        if (advancement != null) {
            player.getAdvancements().award(advancement, "awarded");
        }
    }

    /**
     * {@code player} given quest advancement {@code nookofthedead:quest/<name>}, if not already: none of them shows; the
     * pack's quest book counts them (2026-11-29: what a quest asks that the game has no way to tell, the mod tells it).
     */
    public static void quest(ServerPlayer player, String name) {
        award(player, "quest/" + name);
    }

    /** Whether {@code player} has advancement {@code nookofthedead:<name>}. For tests. */
    public static boolean has(ServerPlayer player, String name) {
        AdvancementHolder advancement = player.level().getServer().getAdvancements().get(NookOfTheDead.id(name));
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    /** The mark on a suppressant brewed and not yet taken out of its stand. */
    private static final String FRESH = "nookofthedead_fresh";
    /** The stand's bottles and reagent as a brew began (the server's thread only: Pre and Post come one after the other). */
    private static ItemStack[] before;                         // null between brews
    private static boolean flesh;

    @net.neoforged.bus.api.SubscribeEvent
    static void onBrewing(net.neoforged.neoforge.event.brewing.PotionBrewEvent.Pre event) {
        before = new ItemStack[3];
        for (int i = 0; i < 3 && i < event.getLength(); i++) {
            before[i] = event.getItem(i).copy();
        }
        flesh = event.getLength() > 3 && event.getItem(3).is(dev.nookofthedead.registry.ZwItems.CLEANSED_FLESH.get());
    }

    /**
     * A suppressant just brewed from cleansed flesh is marked so ({@link dev.nookofthedead.registry.ZwEffects#BREWED}):
     * only the bottles the brew changed, not one found and set in beside them (the review, r4: any looted one got it).
     */
    @net.neoforged.bus.api.SubscribeEvent
    static void onBrew(net.neoforged.neoforge.event.brewing.PotionBrewEvent.Post event) {
        ItemStack[] was = before;
        before = null;
        if (was == null || !flesh) {
            return;
        }
        for (int i = 0; i < was.length && i < event.getLength(); i++) {
            ItemStack now = event.getItem(i);
            if (was[i] != null && !ItemStack.matches(was[i], now) && dev.nookofthedead.registry.ZwEffects.isSuppressant(now)) {
                dev.nookofthedead.registry.ZwEffects.brewed(now);
                net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, now,
                        tag -> tag.putBoolean(FRESH, true));
            }
        }
    }

    /** Bottled Hope: a suppressant the stand brewed, taken out of it. */
    @net.neoforged.bus.api.SubscribeEvent
    static void onBrewed(net.neoforged.neoforge.event.brewing.PlayerBrewedPotionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && dev.nookofthedead.registry.ZwEffects.isSuppressant(event.getStack())
                && dev.nookofthedead.registry.ZwEffects.isBrewed(event.getStack())) {
            award(player, "brewed");
            // counted once, as it first comes out of the stand: not again when set back in and taken out
            net.minecraft.world.item.component.CustomData data = event.getStack().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            if (data != null && data.copyTag().getBooleanOr(FRESH, false)) {
                net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, event.getStack(),
                        tag -> tag.remove(FRESH));
                ZwStats.add(player, ZwStats.SUPPRESSANTS_BREWED, event.getStack().getCount());
            }
        }
    }

    private ZwAdvancements() {}
}
