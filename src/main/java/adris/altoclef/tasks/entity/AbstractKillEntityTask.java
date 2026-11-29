package adris.altoclef.tasks.entity;

import adris.altoclef.AltoClef;
import adris.altoclef.multiversion.item.ItemHelper;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.helpers.LookHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.PlayerSlot;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public abstract class AbstractKillEntityTask extends AbstractDoToEntityTask {
   private static final double OTHER_FORCE_FIELD_RANGE = 2.0;
   private static final double CONSIDER_COMBAT_RANGE = 10.0;

   protected AbstractKillEntityTask() {
      this(10.0, 2.0);
   }

   protected AbstractKillEntityTask(double combatGuardLowerRange, double combatGuardLowerFieldRadius) {
      super(combatGuardLowerRange, combatGuardLowerFieldRadius);
   }

   protected AbstractKillEntityTask(double maintainDistance, double combatGuardLowerRange, double combatGuardLowerFieldRadius) {
      super(maintainDistance, combatGuardLowerRange, combatGuardLowerFieldRadius);
   }

   public static Item bestWeapon(AltoClef mod) {
      List<ItemStack> invStacks = mod.getItemStorage().getItemStacksPlayerInventory(true);
      Item bestItem = StorageHelper.getItemStackInSlot(PlayerSlot.getEquipSlot()).getItem();
      float bestDamage = Float.NEGATIVE_INFINITY;
      if (ItemHelper.isWeapon(bestItem)) {
         bestDamage = ItemHelper.weaponDamage(bestItem);
      }

      for (ItemStack invStack : invStacks) {
         if (ItemHelper.isWeapon(invStack.getItem())) {
            float itemDamage = ItemHelper.weaponDamage(invStack.getItem());
            if (itemDamage > bestDamage) {
               bestItem = invStack.getItem();
               bestDamage = itemDamage;
            }
         }
      }

      return bestItem;
   }

   public static boolean equipWeapon(AltoClef mod) {
      Item bestWeapon = bestWeapon(mod);
      Item equipedWeapon = StorageHelper.getItemStackInSlot(PlayerSlot.getEquipSlot()).getItem();
      if (bestWeapon != null && bestWeapon != equipedWeapon) {
         mod.getSlotHandler().forceEquipItem(bestWeapon);
         return true;
      } else {
         return false;
      }
   }

   @Override
   protected Task onEntityInteract(AltoClef mod, Entity entity) {
      if (!equipWeapon(mod)) {
         float hitProg = mod.getPlayer().getAttackStrengthScale(0.0F);
         if (hitProg >= 1.0F && (mod.getPlayer().onGround() || mod.getPlayer().getDeltaMovement().y() < 0.0 || mod.getPlayer().isInWater())) {
            LookHelper.lookAt(mod, entity.getEyePosition());
            mod.getControllerExtras().attack(entity);
         }
      }

      return null;
   }
}
