package adris.altoclef.tasks;

import adris.altoclef.AltoClef;
import adris.altoclef.tasks.slot.MoveItemToSlotFromInventoryTask;
import adris.altoclef.tasks.slot.ReceiveCraftingOutputSlotTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.RecipeTarget;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.CraftingTableSlot;
import adris.altoclef.util.slots.PlayerSlot;
import adris.altoclef.util.slots.Slot;
import java.util.Optional;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class CraftGenericManuallyTask extends Task {
   private final RecipeTarget target;

   public CraftGenericManuallyTask(RecipeTarget target) {
      this.target = target;
   }

   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      boolean bigCrafting = StorageHelper.isBigCraftingOpen();
      if (!bigCrafting && !StorageHelper.isPlayerInventoryOpen()) {
         ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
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
               return null;
            }

            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
         } else {
            StorageHelper.closeScreen();
         }
      }

      Slot outputSlot = bigCrafting ? CraftingTableSlot.OUTPUT_SLOT : PlayerSlot.CRAFT_OUTPUT_SLOT;
      int requiredPerSlot = (int)Math.ceil((double)this.target.getTargetCount() / this.target.getRecipe().outputCount());

      for (int craftSlot = 0; craftSlot < this.target.getRecipe().getSlotCount(); craftSlot++) {
         ItemTarget toFill = this.target.getRecipe().getSlot(craftSlot);
         Slot currentCraftSlot;
         if (bigCrafting) {
            currentCraftSlot = CraftingTableSlot.getInputSlot(craftSlot, this.target.getRecipe().isBig());
         } else {
            currentCraftSlot = PlayerSlot.getCraftInputSlot(craftSlot);
         }

         ItemStack present = StorageHelper.getItemStackInSlot(currentCraftSlot);
         if (toFill != null && !toFill.isEmpty()) {
            boolean correctItem = toFill.matches(present.getItem());
            boolean isSatisfied = correctItem && present.getCount() >= requiredPerSlot;
            if (!isSatisfied) {
               if (mod.getItemStorage().hasItemInventoryOnly(present.getItem())) {
                  this.setDebugState("Moving item to slot...");
                  return new MoveItemToSlotFromInventoryTask(new ItemTarget(toFill, requiredPerSlot), currentCraftSlot);
               }

               if (!StorageHelper.getItemStackInSlot(outputSlot).isEmpty()) {
                  this.setDebugState("NO MORE to fit: grabbing from output.");
                  return new ReceiveCraftingOutputSlotTask(outputSlot, this.target.getTargetCount());
               }
            } else {
               boolean oversatisfies = present.getCount() > requiredPerSlot;
               if (oversatisfies) {
                  this.setDebugState("OVER SATISFIED slot! Right clicking slot to extract half and spread it out more.");
                  mod.getSlotHandler().clickSlot(currentCraftSlot, 0, ContainerInput.PICKUP);
               }
            }
         } else if (present.getItem() != Items.AIR) {
            this.setDebugState("Found INVALID slot");
            mod.getSlotHandler().clickSlot(currentCraftSlot, 0, ContainerInput.PICKUP);
         }
      }

      ItemStack cursor = StorageHelper.getItemStackInCursorSlot();
      if (!ItemHelper.canStackTogether(StorageHelper.getItemStackInSlot(outputSlot), cursor)) {
         Optional<Slot> toFit = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursor, false).or(() -> StorageHelper.getGarbageSlot(mod));
         if (toFit.isPresent()) {
            mod.getSlotHandler().clickSlot(toFit.get(), 0, ContainerInput.PICKUP);
         } else {
            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
         }
      }

      return !StorageHelper.getItemStackInSlot(outputSlot).isEmpty() ? new ReceiveCraftingOutputSlotTask(outputSlot, this.target.getTargetCount()) : null;
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof CraftGenericManuallyTask task ? task.target.equals(this.target) : false;
   }

   @Override
   protected String toDebugString() {
      return "Crafting: " + this.target;
   }
}
