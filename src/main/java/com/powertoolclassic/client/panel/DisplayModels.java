package com.powertoolclassic.client.panel;

import java.util.function.Predicate;

import net.minecraft.item.ItemStack;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.gtnhlib.blockstate.core.BlockPropertyTrait;
import com.gtnewhorizon.gtnhlib.blockstate.properties.BooleanBlockProperty;
import com.gtnewhorizon.gtnhlib.blockstate.properties.DirectionBlockProperty;
import com.gtnewhorizon.gtnhlib.blockstate.registry.BlockPropertyRegistry;
import com.gtnewhorizon.gtnhlib.client.model.loading.ModelRegistry;
import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.imagedisplay.ImageDisplays;
import com.powertoolclassic.itemdisplay.ItemDisplays;
import com.powertoolclassic.panel.BlockDisplay;
import com.powertoolclassic.panel.TileDisplay;
import com.powertoolclassic.status.MachineStatus;

public class DisplayModels {

    private DisplayModels() {}

    public static void register() {
        ModelRegistry.registerModid(PowerToolClassic.MODID);
        register(ItemDisplays.block);
        register(MachineStatus.block);
        register(ImageDisplays.block);
    }

    private static void register(BlockDisplay<?> block) {
        BlockPropertyRegistry.registerBlockItemProperty(block, new Flag("shown", display -> !display.hidesBase()));
        BlockPropertyRegistry.registerBlockItemProperty(block, new Flag("symbol", TileDisplay::showsSymbol));
        BlockPropertyRegistry.registerBlockItemProperty(block, new AsItem());
        BlockPropertyRegistry.registerBlockItemProperty(block, new Facing());
    }

    private static boolean isReadable(BlockPropertyTrait trait) {
        return trait == BlockPropertyTrait.SupportsWorld || trait == BlockPropertyTrait.SupportsStacks;
    }

    private static class Flag implements BooleanBlockProperty {

        private final String name;
        private final Predicate<TileDisplay<?>> isSet;

        private Flag(String name, Predicate<TileDisplay<?>> isSet) {
            this.name = name;
            this.isSet = isSet;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public boolean hasTrait(BlockPropertyTrait trait) {
            return isReadable(trait);
        }

        @Override
        public Boolean getValue(IBlockAccess world, int x, int y, int z) {
            return !(world.getTileEntity(x, y, z) instanceof TileDisplay<?>display) || isSet.test(display);
        }

        @Override
        public Boolean getValue(ItemStack stack) {
            return true;
        }
    }

    // Why: chunks cut off faint edges, so DisplayBeam draws the beam of a placed display and the model only an item's.
    private static class AsItem implements BooleanBlockProperty {

        @Override
        public String getName() {
            return "item";
        }

        @Override
        public boolean hasTrait(BlockPropertyTrait trait) {
            return isReadable(trait);
        }

        @Override
        public Boolean getValue(IBlockAccess world, int x, int y, int z) {
            return false;
        }

        @Override
        public Boolean getValue(ItemStack stack) {
            return true;
        }
    }

    private static class Facing implements DirectionBlockProperty {

        @Override
        public String getName() {
            return "facing";
        }

        @Override
        public boolean hasTrait(BlockPropertyTrait trait) {
            return isReadable(trait);
        }

        @Override
        public ForgeDirection getValue(IBlockAccess world, int x, int y, int z) {
            return world.getTileEntity(x, y, z) instanceof TileDisplay<?>display ? front(display.facing)
                : ForgeDirection.SOUTH;
        }

        @Override
        public ForgeDirection getValue(ItemStack stack) {
            return ForgeDirection.SOUTH;
        }

        private static ForgeDirection front(int placerYaw) {
            return switch (placerYaw) {
                case 90 -> ForgeDirection.EAST;
                case 180 -> ForgeDirection.SOUTH;
                case 270 -> ForgeDirection.WEST;
                default -> ForgeDirection.NORTH;
            };
        }
    }
}
