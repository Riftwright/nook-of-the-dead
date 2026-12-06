package dev.nookofthedead.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.nookofthedead.client.stranded.StrandedChoice;
import dev.nookofthedead.client.stranded.StrandedTab;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;

/**
 * Stranded in the If on the create-world screen: its own tab after the game's three ({@link StrandedTab}), off each time
 * the screen opens, and what it chose told to the server as the world is made.
 */
@Mixin(CreateWorldScreen.class)
abstract class CreateWorldScreenMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void nookofthedead$fresh(CallbackInfo info) {
        StrandedChoice.reset();
    }

    @ModifyArg(method = "init", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/tabs/MenuTabBar$Builder;addTabs([Lnet/minecraft/client/gui/components/tabs/Tab;)Lnet/minecraft/client/gui/components/tabs/MenuTabBar$Builder;"))
    private Tab[] nookofthedead$ifTab(Tab[] tabs) {
        Tab[] more = java.util.Arrays.copyOf(tabs, tabs.length + 1);
        more[tabs.length] = new StrandedTab((CreateWorldScreen) (Object) this);
        return more;
    }

    @Inject(method = "onCreate", at = @At("HEAD"))
    private void nookofthedead$create(CallbackInfo info) {
        StrandedChoice.submit(((CreateWorldScreen) (Object) this).getUiState().getTargetFolder());
    }
}
