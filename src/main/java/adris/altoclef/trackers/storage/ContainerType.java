package adris.altoclef.trackers.storage;

import adris.altoclef.util.slots.ChestSlot;
import adris.altoclef.util.slots.FurnaceSlot;
import adris.altoclef.util.slots.Slot;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import org.apache.commons.lang3.NotImplementedException;

public enum ContainerType {
   CHEST,
   ENDER_CHEST,
   SHULKER,
   FURNACE,
   BREWING,
   MISC,
   EMPTY;

   public static ContainerType getFromBlock(Block block) {
      if (block instanceof ChestBlock) {
         return CHEST;
      } else if (block instanceof AbstractFurnaceBlock) {
         return FURNACE;
      } else if (block.equals(Blocks.ENDER_CHEST)) {
         return ENDER_CHEST;
      } else if (block instanceof ShulkerBoxBlock) {
         return SHULKER;
      } else if (block instanceof BrewingStandBlock) {
         return BREWING;
      } else {
         return !(block instanceof BarrelBlock) && !(block instanceof DispenserBlock) && !(block instanceof HopperBlock) ? EMPTY : MISC;
      }
   }

   public static boolean screenHandlerMatches(ContainerType type, AbstractContainerMenu handler) {
      switch (type) {
         case CHEST:
         case ENDER_CHEST:
            return handler instanceof ChestMenu;
         case SHULKER:
            return handler instanceof ShulkerBoxMenu;
         case FURNACE:
            return handler instanceof AbstractFurnaceMenu;
         case BREWING:
            return handler instanceof BrewingStandMenu;
         case MISC:
            return handler instanceof DispenserMenu || handler instanceof ChestMenu;
         case EMPTY:
            return false;
         default:
            throw new NotImplementedException("Missed this chest type: " + type);
      }
   }

   public static boolean screenHandlerMatches(ContainerType type) {
      if (Minecraft.getInstance().player != null) {
         AbstractContainerMenu h = Minecraft.getInstance().player.containerMenu;
         if (h != null) {
            return screenHandlerMatches(type, h);
         }
      }

      return false;
   }

   public static boolean screenHandlerMatchesAny() {
      return screenHandlerMatches(CHEST) || screenHandlerMatches(SHULKER) || screenHandlerMatches(FURNACE);
   }

   public static boolean slotTypeMatches(ContainerType type, Slot slot) {
      switch (type) {
         case CHEST:
         case ENDER_CHEST:
         case SHULKER:
            return slot instanceof ChestSlot;
         case FURNACE:
            return slot instanceof FurnaceSlot;
         case BREWING:
            throw new NotImplementedException("Brewing slots not implemented yet.");
         case MISC:
            return true;
         default:
            throw new NotImplementedException("Missed this chest type: " + type);
      }
   }
}
