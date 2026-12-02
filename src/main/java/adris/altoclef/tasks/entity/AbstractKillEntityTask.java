package adris.altoclef.tasks.entity;

import adris.altoclef.AltoClef;
import adris.altoclef.control.PlayerExtraController;
import adris.altoclef.multiversion.item.ItemHelper;
import adris.altoclef.tasksystem.Task;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public abstract class AbstractKillEntityTask extends AbstractDoToEntityTask {
   private static final double OTHER_FORCE_FIELD_RANGE = 2.0;
   private static final double CONSIDER_COMBAT_RANGE = 10.0;

   protected AbstractKillEntityTask() {
      this(CONSIDER_COMBAT_RANGE, OTHER_FORCE_FIELD_RANGE);
   }

   protected AbstractKillEntityTask(double combatGuardLowerRange, double combatGuardLowerFieldRadius) {
      super(combatGuardLowerRange, combatGuardLowerFieldRadius);
   }

   protected AbstractKillEntityTask(double maintainDistance, double combatGuardLowerRange, double combatGuardLowerFieldRadius) {
      super(maintainDistance, combatGuardLowerRange, combatGuardLowerFieldRadius);
   }

   public static Item bestWeapon(AltoClef mod) {
      ItemStack held = mod.getPlayer().getMainHandItem();
      Item bestItem = held.getItem();
      float bestDamage = isMeleeWeapon(held) ? ItemHelper.weaponDamage(bestItem) : Float.NEGATIVE_INFINITY;
      for (ItemStack invStack : mod.getItemStorage().getItemStacksPlayerInventory(false)) {
         if (isMeleeWeapon(invStack)) {
            float itemDamage = ItemHelper.weaponDamage(invStack.getItem());
            if (itemDamage > bestDamage) {
               bestItem = invStack.getItem();
               bestDamage = itemDamage;
            }
         }
      }

      return bestItem;
   }

   private static boolean isMeleeWeapon(ItemStack stack) {
      return ItemHelper.isWeapon(stack.getItem()) && !stack.has(DataComponents.PIERCING_WEAPON);
   }

   public static boolean equipWeapon(AltoClef mod) {
      Item bestWeapon = bestWeapon(mod);
      return bestWeapon != mod.getPlayer().getMainHandItem().getItem() && mod.getSlotHandler().forceEquipItem(bestWeapon);
   }

   @Override
   public boolean isFinished() {
      AltoClef mod = AltoClef.getInstance();
      return AltoClef.inGame() && this.getEntityTarget(mod)
         .filter(entity -> !entity.isAlive() || entity.level() != mod.getWorld() || !mod.getEntityTracker().isEntityReachable(entity))
         .isPresent();
   }

   @Override
   protected double getInteractionReach(AltoClef mod) {
      return mod.getControllerExtras().getMeleeReach();
   }

   @Override
   protected boolean shouldRepositionAtCloseRange() {
      return true;
   }

   @Override
   protected boolean canInteractWithEntity(AltoClef mod, Entity entity, double reach) {
      return mod.getControllerExtras().getMeleeAttackPoint(entity).isPresent();
   }

   @Override
   protected Task onEntityInteract(AltoClef mod, Entity entity) {
      LocalPlayer player = mod.getPlayer();
      PlayerExtraController controller = mod.getControllerExtras();
      if (!player.isUsingItem() && (player.onGround() || player.getDeltaMovement().y() < 0.0 || player.isInWater())
         && !equipWeapon(mod) && controller.canMeleeAttack(true)) {
         controller.getMeleeAttackPoint(entity).ifPresent(aim -> controller.attackMelee(entity, aim, true));
      }

      return null;
   }
}
