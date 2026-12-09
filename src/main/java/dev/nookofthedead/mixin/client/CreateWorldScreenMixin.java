package dev.nookofthedead.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.nookofthedead.client.stranded.StrandedChoice;
import dev.nookofthedead.client.stranded.StrandedTab;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;

/**
 * Starting in the zombie world, on the create-world screen: its own tab after the game's three ({@link StrandedTab}), off each time
 * the screen opens, and what it chose told to the server as the world is made.
 */
@Mixin(CreateWorldScreen.class)
abstract class CreateWorldScreenMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void nookofthedead$fresh(CallbackInfo info) {
        StrandedChoice.reset();
    }

    /** 26.4: a tab's title is given with it to the tab bar, which is built after the game's three. */
    @Redirect(method = "init", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/tabs/MenuTabBar$Builder;build()Lnet/minecraft/client/gui/components/tabs/MenuTabBar;"))
    private MenuTabBar nookofthedead$tab(MenuTabBar.Builder tabs) {
        return tabs.addTab(Component.translatable("createWorld.tab.nookofthedead.title"), new StrandedTab((CreateWorldScreen) (Object) this))
                .build();
    }

    @Inject(method = "onCreate", at = @At("HEAD"))
    private void nookofthedead$create(CallbackInfo info) {
        StrandedChoice.submit(((CreateWorldScreen) (Object) this).getUiState().getTargetFolder());
    }
}
