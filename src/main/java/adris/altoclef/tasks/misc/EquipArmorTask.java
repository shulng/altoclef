package adris.altoclef.tasks.misc;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.tasks.slot.MoveItemToSlotFromInventoryTask;
import adris.altoclef.tasks.squashed.CataloguedResourceTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.PlayerSlot;
import adris.altoclef.util.slots.Slot;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.equipment.Equippable;
import org.apache.commons.lang3.ArrayUtils;

public class EquipArmorTask extends Task {
   private final ItemTarget[] toEquip;

   public EquipArmorTask(ItemTarget... toEquip) {
      this.toEquip = toEquip;
   }

   public EquipArmorTask(Item... toEquip) {
      this(Arrays.stream(toEquip).map(ItemTarget::new).toArray(ItemTarget[]::new));
   }

   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      ItemTarget[] armorsNotEquipped = Arrays.stream(this.toEquip)
         .filter(target -> !StorageHelper.itemTargetsMetInventory(target) && !StorageHelper.isArmorEquipped(target.getMatches()))
         .toArray(ItemTarget[]::new);
      boolean armorMet = armorsNotEquipped.length == 0;
      if (!armorMet) {
         this.setDebugState("Obtaining armor");
         return new CataloguedResourceTask(armorsNotEquipped);
      }

      this.setDebugState("Equipping armor");
      AltoClef mod = AltoClef.getInstance();

      for (ItemTarget targetArmor : this.toEquip) {
         Item[] targetArmorMatches = targetArmor.getMatches();
         if (Arrays.stream(targetArmorMatches).toList().contains(Items.SHIELD)) {
            ShieldItem shield = (ShieldItem)((Item[])Objects.requireNonNull(targetArmor.getMatches()))[0];
            if (shield == null) {
               Debug.logWarning("Item " + targetArmor + " is not armor! Will not equip.");
            } else if (!StorageHelper.isArmorEquipped(shield)) {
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
               }

               Slot toMove = PlayerSlot.getEquipSlot(EquipmentSlot.OFFHAND);
               if (toMove == null) {
                  Debug.logWarning("Invalid armor equip slot for item " + shield.getDescriptionId());
               }

               return new MoveItemToSlotFromInventoryTask(targetArmor, toMove);
            }
         } else {
            Item item = (Item)((Item[])Objects.requireNonNull(targetArmor.getMatches()))[0];
            Optional<Equippable> equipment = adris.altoclef.multiversion.item.ItemHelper.equipmentOf(item);
            if (equipment.isEmpty()) {
               Debug.logWarning("Item " + targetArmor + " is not armor! Will not equip.");
            } else if (!StorageHelper.isArmorEquipped(item)) {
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
               }

               EquipmentSlot equipmentSlot = equipment.orElseThrow().slot();
               Slot toMove = PlayerSlot.getEquipSlot(equipmentSlot);
               if (toMove == null) {
                  Debug.logWarning("Invalid armor equip slot for item " + item.getDescriptionId() + ": " + equipmentSlot);
               }

               return new MoveItemToSlotFromInventoryTask(targetArmor, toMove);
            }
         }
      }

      return null;
   }

   @Override
   public boolean isFinished() {
      return this.armorEquipped();
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof EquipArmorTask task ? Arrays.equals(task.toEquip, this.toEquip) : false;
   }

   @Override
   protected String toDebugString() {
      return "Equipping armor " + ArrayUtils.toString(this.toEquip);
   }

   private boolean armorTestAll(Predicate<Item> armorSatisfies) {
      return Arrays.stream(this.toEquip).allMatch(target -> Arrays.stream(target.getMatches()).anyMatch(armorSatisfies));
   }

   public boolean armorEquipped() {
      return this.armorTestAll(item -> StorageHelper.isArmorEquipped(item));
   }
}
