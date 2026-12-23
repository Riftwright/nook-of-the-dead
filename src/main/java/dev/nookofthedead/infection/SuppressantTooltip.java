package dev.nookofthedead.infection;

import dev.nookofthedead.NookOfTheDead;
import dev.nookofthedead.registry.ZwEffects;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * How long a suppressant holds, on its bottle: "Suppression (15:00)", as the game's own potions say how long they last. Its
 * effect is an instant one, so the game writes no time by it, and nothing a player read said it (the play-through of
 * 2026-12-14; the user, 2026-12-22). The world's own setting, a long one twice as much.
 */
@EventBusSubscriber(modid = NookOfTheDead.MODID)
public final class SuppressantTooltip {
    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!ZwEffects.isSuppressant(stack)) {
            return;
        }
        int ticks = ZwEffects.isLong(stack) ? Infection.longDose() : Infection.full();
        event.getToolTip().replaceAll(line -> names(line)
                ? Component.translatable("potion.withDuration", line, StringUtil.formatTickDuration(ticks, 20.0F)).withStyle(line.getStyle()) : line);
    }

    /** Whether {@code line} is the effect's own: its name, or its name with its level. */
    private static boolean names(Component line) {
        return line.getContents() instanceof TranslatableContents words && (words.getKey().equals(ZwEffects.SUPPRESSANT.get().getDescriptionId())
                || words.getKey().equals("potion.withAmplifier") && words.getArgs()[0] instanceof Component name && names(name));
    }

    private SuppressantTooltip() {}
}
