package adris.altoclef.tasks.container;

import adris.altoclef.AltoClef;
import adris.altoclef.tasks.CraftGenericManuallyTask;
import adris.altoclef.tasks.CraftGenericWithRecipeBooksTask;
import adris.altoclef.tasks.CraftInInventoryTask;
import adris.altoclef.tasks.movement.TimeoutWanderTask;
import adris.altoclef.tasks.resources.CollectRecipeCataloguedResourcesTask;
import adris.altoclef.tasks.slot.MoveInaccessibleItemToInventoryTask;
import adris.altoclef.tasks.slot.ReceiveCraftingOutputSlotTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.JankCraftingRecipeMapping;
import adris.altoclef.util.RecipeTarget;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.PlayerSlot;
import adris.altoclef.util.slots.Slot;
import adris.altoclef.util.time.TimerGame;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;
import net.minecraft.world.level.block.Blocks;

class DoCraftInTableTask extends DoStuffInContainerTask {
   private final float CRAFT_RESET_TIMER_BONUS_SECONDS = 10.0F;
   private final RecipeTarget[] _targets;
   private final boolean _collect;
   private final CollectRecipeCataloguedResourcesTask _collectTask;
   private final TimerGame _craftResetTimer = new TimerGame(10.0);
   private int _craftCount;

   public DoCraftInTableTask(RecipeTarget[] targets, boolean collect, boolean ignoreUncataloguedSlots) {
      super(Blocks.CRAFTING_TABLE, new ItemTarget("crafting_table"));
      this._collectTask = new CollectRecipeCataloguedResourcesTask(false, targets);
      this._targets = targets;
      this._collect = collect;
   }

   public DoCraftInTableTask(RecipeTarget[] targets) {
      this(targets, true, false);
   }

   @Override
   protected void onStart() {
      super.onStart();
      AltoClef mod = AltoClef.getInstance();
      mod.getBehaviour().push();
      this._craftCount = 0;
      ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
      if (!cursorStack.isEmpty()) {
         Optional<Slot> moveTo = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursorStack, false);
         moveTo.ifPresent(slot -> mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP));
         if (ItemHelper.canThrowAwayStack(mod, cursorStack)) {
            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
         }

         StorageHelper.getGarbageSlot(mod).ifPresent(slot -> mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP));
         mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
      } else {
         StorageHelper.closeScreen();
      }

      this._collectTask.reset();
      mod.getBehaviour().addProtectedItems(this.getMaterialsArray());
   }

   @Override
   protected void onStop(Task interruptTask) {
      ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
      AltoClef mod = AltoClef.getInstance();
      if (cursorStack.isEmpty()) {
         StorageHelper.closeScreen();
      } else {
         Optional<Slot> moveToSlot = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursorStack, false);
         moveToSlot.ifPresent(slot -> mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP));
         if (ItemHelper.canThrowAwayStack(mod, cursorStack)) {
            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
         }

         Optional<Slot> garbageSlot = StorageHelper.getGarbageSlot(mod);
         garbageSlot.ifPresent(slot -> mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP));
         mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
      }

      super.onStop(interruptTask);
      mod.getBehaviour().pop();
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();

      for (BlockPos craftingTablePos : mod.getBlockScanner().getKnownLocations(Blocks.CRAFTING_TABLE)) {
         mod.getBehaviour().avoidBlockBreaking(craftingTablePos);
      }

      if (StorageHelper.isPlayerInventoryOpen() && StorageHelper.getItemStackInCursorSlot().isEmpty()) {
         Item outputItem = StorageHelper.getItemStackInSlot(PlayerSlot.CRAFT_OUTPUT_SLOT).getItem();

         for (RecipeTarget target : this._targets) {
            if (target.getOutputItem() == outputItem && mod.getItemStorage().getItemCount(target.getOutputItem()) < target.getTargetCount()) {
               return new ReceiveCraftingOutputSlotTask(PlayerSlot.CRAFT_OUTPUT_SLOT, target.getTargetCount());
            }
         }
      }

      if (this._collect && !this._collectTask.isFinished() && !StorageHelper.hasRecipeMaterialsOrTarget(mod, this._targets)) {
         return this._collectTask;
      }

      if (!this.isContainerOpen(mod)) {
         this._craftResetTimer.reset();
      }

      if (!this.thisOrChildSatisfies(task -> task instanceof CraftInInventoryTask)) {
         for (RecipeTarget target : this._targets) {
            for (int slot = 0; slot < target.getRecipe().getSlotCount(); slot++) {
               ItemTarget toCheck = target.getRecipe().getSlot(slot);
               if (StorageHelper.isItemInaccessibleToContainer(mod, toCheck)) {
                  return new MoveInaccessibleItemToInventoryTask(toCheck);
               }
            }
         }
      }

      return super.onTick();
   }

   @Override
   protected boolean isSubTaskEqual(DoStuffInContainerTask other) {
      return other instanceof DoCraftInTableTask task ? Arrays.equals(task._targets, this._targets) : false;
   }

   @Override
   protected boolean isContainerOpen(AltoClef mod) {
      return mod.getPlayer().containerMenu instanceof CraftingMenu;
   }

   @Override
   protected Task containerSubTask(AltoClef mod) {
      float interval = mod.getModSettings().getContainerItemMoveDelay() * 10.0F + 10.0F;
      this._craftResetTimer.setInterval(interval);
      if (this._craftResetTimer.elapsed()) {
         return new TimeoutWanderTask(5.0F);
      }

      for (RecipeTarget target : this._targets) {
         if (mod.getItemStorage().getItemCount(target.getOutputItem()) < target.getTargetCount()) {
            Optional<RecipeDisplayEntry> recipeToSend = JankCraftingRecipeMapping.getMinecraftMappedRecipe(target.getRecipe(), target.getOutputItem());
            if (mod.getModSettings().shouldUseCraftingBookToCraft() && recipeToSend.isPresent()) {
               return new CraftGenericWithRecipeBooksTask(target);
            }

            return new CraftGenericManuallyTask(target);
         }
      }

      return null;
   }

   @Override
   public boolean isFinished() {
      return this._craftCount >= this._targets.length;
   }

   @Override
   protected double getCostToMakeNew(AltoClef mod) {
      Optional<BlockPos> closestCraftingTable = mod.getBlockScanner().getNearestBlock(Blocks.CRAFTING_TABLE);
      if (closestCraftingTable.isPresent() && closestCraftingTable.get().closerToCenterThan(mod.getPlayer().position(), 40.0)) {
         return Double.POSITIVE_INFINITY;
      } else {
         return !mod.getItemStorage().hasItem(ItemHelper.LOG) && mod.getItemStorage().getItemCount(ItemHelper.PLANKS) < 4 ? 100.0 : 10.0;
      }
   }

   private Item[] getMaterialsArray() {
      List<Item> result = new ArrayList<>();

      for (RecipeTarget target : this._targets) {
         for (int i = 0; i < target.getRecipe().getSlotCount(); i++) {
            ItemTarget materialTarget = target.getRecipe().getSlot(i);
            if (materialTarget != null && materialTarget.getMatches() != null) {
               Collections.addAll(result, materialTarget.getMatches());
            }
         }
      }

      return result.toArray(new Item[0]);
   }
}
