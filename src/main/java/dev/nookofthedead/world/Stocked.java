package dev.nookofthedead.world;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import dev.nookofthedead.NookOfTheDead;
import dev.nookworks.cooking.PlacedBowlsBlock;
import dev.nookworks.cooking.PlacedBowlsBlockEntity;
import dev.nookworks.decor.PlacedBooksBlock;
import dev.nookworks.decor.PlacedBooksBlockEntity;
import dev.nookworks.decor.PlacedBottlesBlock;
import dev.nookworks.decor.PlacedBottlesBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModKitchen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/**
 * What the town's buildings show set down, held as shown (the user's play, 2026-11-30: "置いてる瓶を拾うときに、1本なら普通
 * に拾えるけど、2本以上だと拾った瞬間に瓶が消える"). Some of the templates' stands showed things with nothing kept in them:
 * taken, one gave nothing and the stand went, or the shelf's book was gone. Over the templates (the audit, 2026-11-30):
 * <ul>
 * <li>Nookworks' set-down bottles: 180 of 299 (empty bottles, or water where one shows something in it);
 * <li>chiseled bookshelves: 54 of 166, books shown in slots that held none;
 * <li>Nookworks' set-down books: 8 of 16; set-down bowls: 8 of 13.
 * </ul>
 * Each is given what it shows as it is set down ({@link #STOCKED}), and one set down so before this ({@link #stock}) as it
 * is first touched or broken.
 */
@EventBusSubscriber(modid = NookOfTheDead.MODID)
public final class Stocked {
    /** The processor: each stand's things kept with it, as many as it shows. */
    public static final StructureProcessor STOCKED = new StructureProcessor() {
        @Override
        public StructureTemplate.@Nullable StructureBlockInfo processBlock(LevelReader level, BlockPos target, BlockPos reference,
                StructureTemplate.StructureBlockInfo original, StructureTemplate.StructureBlockInfo processed, StructurePlaceSettings settings,
                @Nullable StructureTemplate template) {
            if (processed == null) {
                return null;
            }
            BlockState state = processed.state();
            CompoundTag nbt = processed.nbt() == null ? new CompoundTag() : processed.nbt().copy();
            ListTag had = nbt.getListOrEmpty("Items");
            ListTag items;
            if (state.is(ModBlocks.PLACED_BOTTLES.get())) {
                items = filled(had, state.getValue(PlacedBottlesBlock.BOTTLES), i -> state.getValue(PlacedBottlesBlock.FILLED.get(i)) ? water() : "minecraft:glass_bottle");
            } else if (state.is(ModBlocks.PLACED_BOOKS.get())) {
                items = filled(had, state.getValue(PlacedBooksBlock.BOOKS), i -> "minecraft:book");
            } else if (state.is(ModKitchen.PLACED_BOWLS.get())) {
                items = filled(had, state.getValue(PlacedBowlsBlock.BOWLS), i -> "minecraft:bowl");
            } else if (state.is(Blocks.CHISELED_BOOKSHELF)) {
                items = shelved(had, state);
            } else {
                return processed;
            }
            if (items == null) {
                return processed;
            }
            nbt.put("Items", items);
            return new StructureTemplate.StructureBlockInfo(processed.pos(), state, nbt);
        }

        @Override
        public MapCodec<? extends StructureProcessor> codec() {
            return MapCodec.unit(this);                               // made in place, never written out
        }
    };

    /** {@code had}, made up to {@code shown} in places 0 on; null if it holds as many already. */
    private static @Nullable ListTag filled(ListTag had, int shown, java.util.function.IntFunction<Object> what) {
        if (had.size() >= shown) {
            return null;
        }
        ListTag items = new ListTag();
        for (int i = 0; i < shown; i++) {
            items.add(item(i, what.apply(i)));
        }
        return items;
    }

    /** A bookshelf's {@code had}, with a book in each slot shown taken and holding none; null if none is missing. */
    private static @Nullable ListTag shelved(ListTag had, BlockState state) {
        java.util.Set<Integer> held = new java.util.HashSet<>();
        for (int i = 0; i < had.size(); i++) {
            held.add((int) had.getCompoundOrEmpty(i).getByteOr("Slot", (byte) -1));
        }
        ListTag items = had.copy();
        boolean added = false;
        for (int slot = 0; slot < ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.size(); slot++) {
            if (state.getValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(slot)) && !held.contains(slot)) {
                items.add(item(slot, "minecraft:book"));
                added = true;
            }
        }
        return added ? items : null;
    }

    /** An item's saved form: an id, or (water) a potion. */
    private static CompoundTag item(int slot, Object what) {
        CompoundTag item = new CompoundTag();
        item.putByte("Slot", (byte) slot);
        item.putInt("count", 1);
        if (what instanceof CompoundTag potion) {
            item.putString("id", "minecraft:potion");
            item.put("components", potion);
        } else {
            item.putString("id", (String) what);
        }
        return item;
    }

    /** Water's potion contents, as saved. */
    private static CompoundTag water() {
        CompoundTag contents = new CompoundTag();
        contents.putString("potion", "minecraft:water");
        CompoundTag components = new CompoundTag();
        components.put("minecraft:potion_contents", contents);
        return components;
    }

    /** The stand or shelf at {@code pos} given what it shows and does not hold; whether it needed any. */
    public static boolean stock(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        var entity = level.getBlockEntity(pos);
        boolean given = false;
        if (entity instanceof PlacedBottlesBlockEntity bottles && state.is(ModBlocks.PLACED_BOTTLES.get())) {
            for (int i = bottles.count(); i < state.getValue(PlacedBottlesBlock.BOTTLES); i++) {
                given |= bottles.add(state.getValue(PlacedBottlesBlock.FILLED.get(i)) ? waterBottle() : new ItemStack(Items.GLASS_BOTTLE));
            }
        } else if (entity instanceof PlacedBooksBlockEntity books && state.is(ModBlocks.PLACED_BOOKS.get())) {
            for (int i = books.count(); i < state.getValue(PlacedBooksBlock.BOOKS); i++) {
                given |= books.add(new ItemStack(Items.BOOK), 0.0F, state.getValue(PlacedBooksBlock.STANDING), level.getRandom());
            }
        } else if (entity instanceof PlacedBowlsBlockEntity bowls && state.is(ModKitchen.PLACED_BOWLS.get())) {
            for (int i = bowls.count(); i < state.getValue(PlacedBowlsBlock.BOWLS); i++) {
                given |= bowls.add(new ItemStack(Items.BOWL));
            }
        } else if (entity instanceof ChiseledBookShelfBlockEntity shelf && state.is(Blocks.CHISELED_BOOKSHELF)) {
            for (int slot = 0; slot < ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.size(); slot++) {
                if (state.getValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(slot)) && shelf.getItem(slot).isEmpty()) {
                    shelf.setItem(slot, new ItemStack(Items.BOOK));
                    given = true;
                }
            }
        }
        return given;
    }

    private static ItemStack waterBottle() {
        ItemStack stack = new ItemStack(Items.POTION);
        stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER));
        return stack;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().isClientSide()) {
            stock(event.getLevel(), event.getPos());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onBreak(BreakBlockEvent event) {
        if (event.getLevel() instanceof Level level && !level.isClientSide()) {
            stock(level, event.getPos());
        }
    }

    private Stocked() {}
}
