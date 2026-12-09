package dev.nookofthedead.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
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

    /**
     * 26.4: a tab's title is given with it to the tab bar, which is built after the game's three. Wrapped, not redirected,
     * so that another mod may add a tab of its own there too (a second redirect of the same call would fail to apply).
     */
    @WrapOperation(method = "init", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/tabs/MenuTabBar$Builder;build()Lnet/minecraft/client/gui/components/tabs/MenuTabBar;"))
    private MenuTabBar nookofthedead$tab(MenuTabBar.Builder tabs, Operation<MenuTabBar> build) {
        return build.call(tabs.addTab(Component.translatable("createWorld.tab.nookofthedead.title"),
                new StrandedTab((CreateWorldScreen) (Object) this)));
    }

    @Inject(method = "onCreate", at = @At("HEAD"))
    private void nookofthedead$create(CallbackInfo info) {
        StrandedChoice.submit(((CreateWorldScreen) (Object) this).getUiState().getTargetFolder());
    }
}
