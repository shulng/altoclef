package adris.altoclef.tasks;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.tasks.slot.EnsureFreePlayerCraftingGridTask;
import adris.altoclef.tasks.slot.ReceiveCraftingOutputSlotTask;
import adris.altoclef.tasksystem.ITaskUsesCraftingGrid;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.JankCraftingRecipeMapping;
import adris.altoclef.util.RecipeTarget;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.CraftingTableSlot;
import adris.altoclef.util.slots.PlayerSlot;
import adris.altoclef.util.slots.Slot;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;

public class CraftGenericWithRecipeBooksTask extends Task implements ITaskUsesCraftingGrid {
   private final RecipeTarget target;

   public CraftGenericWithRecipeBooksTask(RecipeTarget target) {
      this.target = target;
   }

   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      boolean isBigCraftingOpen = StorageHelper.isBigCraftingOpen();
      boolean isPlayerInventoryOpen = StorageHelper.isPlayerInventoryOpen();
      ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
      if (!isBigCraftingOpen && !isPlayerInventoryOpen) {
         if (!cursorStack.isEmpty()) {
            Optional<Slot> moveTo = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursorStack, false);
            if (moveTo.isPresent()) {
               mod.getSlotHandler().clickSlot(moveTo.get(), 0, ContainerInput.PICKUP);
               return null;
            }

            if (ItemHelper.canThrowAwayStack(mod, cursorStack)) {
               mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
               return null;
            }

            Optional<Slot> garbage = StorageHelper.getGarbageSlot(mod);
            if (garbage.isPresent()) {
               mod.getSlotHandler().clickSlot(garbage.get(), 0, ContainerInput.PICKUP);
            }

            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
         } else {
            StorageHelper.closeScreen();
         }
      }

      Slot outputSlot = isBigCraftingOpen ? CraftingTableSlot.OUTPUT_SLOT : PlayerSlot.CRAFT_OUTPUT_SLOT;
      ItemStack output = StorageHelper.getItemStackInSlot(outputSlot);
      if (this.target.getOutputItem() == output.getItem() && mod.getItemStorage().getItemCount(this.target.getOutputItem()) < this.target.getTargetCount()) {
         return new ReceiveCraftingOutputSlotTask(outputSlot, this.target.getTargetCount());
      }

      if (!cursorStack.isEmpty()) {
         Optional<Slot> moveTo = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursorStack, false);
         if (moveTo.isPresent()) {
            mod.getSlotHandler().clickSlot(moveTo.get(), 0, ContainerInput.PICKUP);
            return null;
         } else if (ItemHelper.canThrowAwayStack(mod, cursorStack)) {
            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
            return null;
         } else {
            Optional<Slot> garbage = StorageHelper.getGarbageSlot(mod);
            garbage.ifPresent(slot -> mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP));
            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
            return null;
         }
      } else {
         if (!isBigCraftingOpen) {
            PlayerSlot[] playerInputSlots = PlayerSlot.CRAFT_INPUT_SLOTS;

            for (PlayerSlot playerInputSlot : playerInputSlots) {
               ItemStack playerInput = StorageHelper.getItemStackInSlot(playerInputSlot);
               if (!playerInput.isEmpty()) {
                  return new EnsureFreePlayerCraftingGridTask();
               }
            }
         }

         Optional<RecipeDisplayEntry> recipeToSend = JankCraftingRecipeMapping.getMinecraftMappedRecipe(this.target.getRecipe(), this.target.getOutputItem());
         if (recipeToSend.isPresent() && mod.getSlotHandler().canDoSlotAction()) {
            LocalPlayer player = Minecraft.getInstance().player;
            assert player != null;
            mod.getController().handlePlaceRecipe(player.containerMenu.containerId, recipeToSend.get().id(), true);
            mod.getSlotHandler().registerSlotAction();
         }

         return null;
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   protected boolean isEqual(Task other) {
      if (other instanceof CraftGenericWithRecipeBooksTask task) {
         boolean isEqual = task.target.equals(this.target);
         if (!isEqual) {
            Debug.logInternal("Task targets are not equal");
         }

         return isEqual;
      } else {
         Debug.logInternal("Task is not an instance of CraftGenericWithRecipeBooksTask");
         return false;
      }
   }

   @Override
   protected String toDebugString() {
      return this.getClass().getSimpleName() + " (w/ RECIPE): " + this.target;
   }
}
