package adris.altoclef.tasks.container;

import adris.altoclef.AltoClef;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.tasks.ResourceTask;
import adris.altoclef.tasks.slot.EnsureFreeInventorySlotTask;
import adris.altoclef.tasks.slot.MoveItemToSlotFromInventoryTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.PlayerSlot;
import adris.altoclef.util.slots.Slot;
import adris.altoclef.util.slots.SmithingTableSlot;
import adris.altoclef.util.time.TimerGame;
import java.util.Optional;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

public class UpgradeInSmithingTableTask extends ResourceTask {
   private final ItemTarget _tool;
   private final ItemTarget _template;
   private final ItemTarget _material;
   private final ItemTarget _output;
   private final Task _innerTask;

   public UpgradeInSmithingTableTask(ItemTarget tool, ItemTarget material, ItemTarget output) {
      super(output);
      this._tool = new ItemTarget(tool, output.getTargetCount());
      this._material = new ItemTarget(material, output.getTargetCount());
      this._template = new ItemTarget("netherite_upgrade_smithing_template", output.getTargetCount());
      this._output = output;
      this._innerTask = new UpgradeInSmithingTableTask.UpgradeInSmithingTableInternalTask();
   }

   @Override
   protected boolean shouldAvoidPickingUp(AltoClef mod) {
      return false;
   }

   @Override
   protected void onResourceStart(AltoClef mod) {
   }

   private int getItemsInSlot(Slot slot, ItemTarget match) {
      ItemStack stack = StorageHelper.getItemStackInSlot(slot);
      return !stack.isEmpty() && match.matches(stack.getItem()) ? stack.getCount() : 0;
   }

   @Override
   protected Task onResourceTick(AltoClef mod) {
      boolean inSmithingTable = mod.getPlayer().containerMenu instanceof SmithingMenu;
      int templatesInSlot = inSmithingTable ? this.getItemsInSlot(SmithingTableSlot.INPUT_SLOT_TEMPLATE, this._template) : 0;
      int materialsInSlot = inSmithingTable ? this.getItemsInSlot(SmithingTableSlot.INPUT_SLOT_MATERIALS, this._material) : 0;
      int toolsInSlot = inSmithingTable ? this.getItemsInSlot(SmithingTableSlot.INPUT_SLOT_TOOL, this._tool) : 0;
      int ouputInSlot = inSmithingTable ? this.getItemsInSlot(SmithingTableSlot.OUTPUT_SLOT, this._output) : 0;
      int desiredOutput = this._output.getTargetCount() - ouputInSlot;
      if (mod.getItemStorage().getItemCount(this._tool) + toolsInSlot >= desiredOutput
         && mod.getItemStorage().getItemCount(this._material) + materialsInSlot >= desiredOutput
         && mod.getItemStorage().getItemCount(this._template) + templatesInSlot >= desiredOutput) {
         if (StorageHelper.isArmorEquipped(this._tool.getMatches())) {
            if (!(mod.getPlayer().containerMenu instanceof InventoryMenu)) {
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

               this.setDebugState("Quickly removing equipped armor");
               return null;
            }

            if (mod.getItemStorage().hasEmptyInventorySlot()) {
               return new EnsureFreeInventorySlotTask();
            }

            for (Slot armorSlot : PlayerSlot.ARMOR_SLOTS) {
               if (this._tool.matches(StorageHelper.getItemStackInSlot(armorSlot).getItem())) {
                  this.setDebugState("Quickly removing equipped armor");
                  mod.getSlotHandler().clickSlot(armorSlot, 0, ContainerInput.QUICK_MOVE);
                  return null;
               }
            }
         }

         this.setDebugState("Smithing...");
         return this._innerTask;
      } else {
         this.setDebugState("Getting materials + tools");
         return TaskCatalogue.getSquashedItemTask(this._tool, this._material, this._template);
      }
   }

   @Override
   protected void onResourceStop(AltoClef mod, Task interruptTask) {
   }

   @Override
   protected boolean isEqualResource(ResourceTask other) {
      return !(other instanceof UpgradeInSmithingTableTask task)
         ? false
         : task._tool.equals(this._tool) && task._output.equals(this._output) && task._material.equals(this._material);
   }

   @Override
   protected String toDebugStringName() {
      return "Upgrading " + this._tool.toString() + " + " + this._material.toString() + " -> " + this._output.toString();
   }

   public ItemTarget getTools() {
      return this._tool;
   }

   public ItemTarget getMaterials() {
      return this._material;
   }

   private class UpgradeInSmithingTableInternalTask extends DoStuffInContainerTask {
      private final TimerGame _invTimer = new TimerGame(0.0);

      public UpgradeInSmithingTableInternalTask() {
         super(Blocks.SMITHING_TABLE, new ItemTarget("smithing_table"));
      }

      @Override
      protected boolean isSubTaskEqual(DoStuffInContainerTask other) {
         return true;
      }

      @Override
      protected boolean isContainerOpen(AltoClef mod) {
         return mod.getPlayer().containerMenu instanceof SmithingMenu;
      }

      @Override
      protected Task containerSubTask(AltoClef mod) {
         this.setDebugState("Smithing...");
         this._invTimer.setInterval(mod.getModSettings().getContainerItemMoveDelay());
         if (!this._invTimer.elapsed()) {
            return null;
         } else {
            this._invTimer.reset();
            Slot templateSlot = SmithingTableSlot.INPUT_SLOT_TEMPLATE;
            Slot materialSlot = SmithingTableSlot.INPUT_SLOT_MATERIALS;
            Slot toolSlot = SmithingTableSlot.INPUT_SLOT_TOOL;
            Slot outputSlot = SmithingTableSlot.OUTPUT_SLOT;
            ItemStack currentTemplates = StorageHelper.getItemStackInSlot(templateSlot);
            ItemStack currentMaterials = StorageHelper.getItemStackInSlot(materialSlot);
            ItemStack currentTools = StorageHelper.getItemStackInSlot(toolSlot);
            ItemStack currentOutput = StorageHelper.getItemStackInSlot(outputSlot);
            if (!currentOutput.isEmpty()) {
               mod.getSlotHandler().clickSlot(outputSlot, 0, ContainerInput.QUICK_MOVE);
               return null;
            } else if (currentMaterials.isEmpty() || !UpgradeInSmithingTableTask.this._material.matches(currentMaterials.getItem())) {
               return new MoveItemToSlotFromInventoryTask(new ItemTarget(UpgradeInSmithingTableTask.this._material, 1), materialSlot);
            } else if (currentTools.isEmpty() || !UpgradeInSmithingTableTask.this._tool.matches(currentTools.getItem())) {
               return new MoveItemToSlotFromInventoryTask(new ItemTarget(UpgradeInSmithingTableTask.this._tool, 1), toolSlot);
            } else if (!currentTemplates.isEmpty() && UpgradeInSmithingTableTask.this._template.matches(currentTemplates.getItem())) {
               this.setDebugState("PROBLEM: Nothing to do!");
               return null;
            } else {
               return new MoveItemToSlotFromInventoryTask(new ItemTarget(UpgradeInSmithingTableTask.this._template, 1), templateSlot);
            }
         }
      }

      @Override
      protected double getCostToMakeNew(AltoClef mod) {
         int price = 400;
         if (mod.getItemStorage().hasItem(ItemHelper.LOG) || mod.getItemStorage().getItemCount(ItemHelper.PLANKS) >= 4) {
            price -= 125;
         }

         if (mod.getItemStorage().getItemCount(Items.FLINT) >= 2) {
            price -= 125;
         }

         return price;
      }
   }
}
