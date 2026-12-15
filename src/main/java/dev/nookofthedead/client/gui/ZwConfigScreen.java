package dev.nookofthedead.client.gui;

import dev.nookofthedead.client.gui.settings.SettingsScreen;
import dev.nookofthedead.client.settings.ZwSettings;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModContainer;
import org.jspecify.annotations.Nullable;

/** Mods > Nook of the Dead > Config: the series' settings screen with this mod's settings on it ({@link ZwSettings}). */
public final class ZwConfigScreen extends SettingsScreen {
    public ZwConfigScreen(ModContainer mod, @Nullable Screen parent) {
        super(mod, parent, Component.translatable("nookofthedead.configuration.title"), "nookofthedead.settings.", ZwSettings.groups());
    }
}
