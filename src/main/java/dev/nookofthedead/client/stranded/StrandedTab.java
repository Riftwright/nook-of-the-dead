package dev.nookofthedead.client.stranded;

import dev.nookofthedead.Stranded;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.tabs.GridLayoutTab;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;

/**
 * The create-world screen's fourth tab, "Nook of the Dead" (the user, 2026-11-30: "完全に別のルール、モードだとわかる方法を考えて。
 * …メニューのタブ足してもいいかもね"; named so on 2026-12-06): starting in the zombie world on or off, the rules it changes set
 * out under it, and its settings - the things to start with, and the difficulty fixed or rising, and only where it rises,
 * how fast (the user, 2026-12-06: "最初に固定・変動だけを選ばせて、変動を選んだときだけ、難度上昇の速さを選べる").
 * Since 2026-12-14 the choice reads "難易度の上昇：なし／日ごとに上がる": the game's own "難易度" is on the same screen.
 */
public final class StrandedTab extends GridLayoutTab {
    private static final int WIDTH = 260;

    public StrandedTab(CreateWorldScreen screen) {
        super(Component.translatable("createWorld.tab.nookofthedead.title"));
        Font font = Minecraft.getInstance().font;
        GridLayout.RowHelper rows = this.layout.rowSpacing(8).createRowHelper(1);
        rows.defaultCellSetting().alignHorizontallyCenter();    // the rules may be wider than the buttons (in Spanish they are)
        rows.addChild(CycleButton.onOffBuilder(StrandedChoice.on)
                .create(0, 0, WIDTH, 20, Component.translatable("createWorld.nookofthedead.stranded"), (button, value) -> {
                    StrandedChoice.on = value;
                    screen.getUiState().onChanged();
                }));
        MultiLineTextWidget rules = new MultiLineTextWidget(Component.translatable("createWorld.nookofthedead.stranded.rules"), font)
                .setMaxWidth(300);
        rows.addChild(rules, rows.newCellSettings().alignHorizontallyCenter());
        CycleButton<Stranded.Kit> kit = rows.addChild(CycleButton.<Stranded.Kit>builder(
                k -> Component.translatable("createWorld.nookofthedead.stranded.kit." + k.getSerializedName()), StrandedChoice.kit)
                .withValues(Stranded.Kit.values())
                .create(0, 0, WIDTH, 20, Component.translatable("createWorld.nookofthedead.stranded.kit"), (button, value) -> StrandedChoice.kit = value));
        CycleButton<Boolean> rise = rows.addChild(CycleButton.<Boolean>builder(
                r -> Component.translatable("createWorld.nookofthedead.stranded.rise." + (r ? "rising" : "fixed")), StrandedChoice.rising)
                .withValues(false, true)
                .withTooltip(r -> net.minecraft.client.gui.components.Tooltip.create(Component.translatable("createWorld.nookofthedead.stranded.rise.tooltip")))
                .create(0, 0, WIDTH, 20, Component.translatable("createWorld.nookofthedead.stranded.rise"), (button, value) -> {
                    StrandedChoice.rising = value;
                    screen.getUiState().onChanged();
                }));
        CycleButton<Stranded.Pace> pace = rows.addChild(CycleButton.<Stranded.Pace>builder(
                p -> Component.translatable("createWorld.nookofthedead.stranded.pace." + p.getSerializedName()), StrandedChoice.pace)
                .withValues(Stranded.Pace.SLOW, Stranded.Pace.NORMAL, Stranded.Pace.FAST)
                .create(0, 0, WIDTH, 20, Component.translatable("createWorld.nookofthedead.stranded.pace"), (button, value) -> StrandedChoice.pace = value));
        screen.getUiState().addListener(state -> {
            // in Hardcore nobody wakes again in the If: dead is the game's own end (the user, 2026-12-22)
            rules.setMessage(Component.translatable("createWorld.nookofthedead.stranded.rules" + (state.isHardcore() ? ".hardcore" : "")));
            kit.active = StrandedChoice.on;
            rise.active = StrandedChoice.on;
            pace.active = StrandedChoice.on;
            pace.visible = StrandedChoice.rising;               // how fast, only where it rises
        });
    }
}
