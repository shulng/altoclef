package adris.altoclef.tasks.resources;

import adris.altoclef.AltoClef;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.multiversion.item.ItemVer;
import adris.altoclef.tasks.container.SmeltInSmokerTask;
import adris.altoclef.tasks.movement.PickupDroppedItemTask;
import adris.altoclef.tasks.movement.TimeoutWanderTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.SmeltTarget;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.SmokerSlot;
import adris.altoclef.util.time.TimerGame;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class CollectMeatTask extends Task {
   public static final CollectMeatTask.CookableFoodTarget[] COOKABLE_FOODS = new CollectMeatTask.CookableFoodTarget[]{
      new CollectMeatTask.CookableFoodTarget("beef", Cow.class),
      new CollectMeatTask.CookableFoodTarget("porkchop", Pig.class),
      new CollectMeatTask.CookableFoodTarget("chicken", Chicken.class),
      new CollectMeatTask.CookableFoodTarget("mutton", Sheep.class),
      new CollectMeatTask.CookableFoodTarget("rabbit", Rabbit.class)
   };
   private final double unitsNeeded;
   private final TimerGame checkNewOptionsTimer = new TimerGame(10.0);
   private SmeltInSmokerTask smeltTask = null;
   private Task currentResourceTask = null;

   public CollectMeatTask(double unitsNeeded) {
      this.unitsNeeded = unitsNeeded;
   }

   private static double getFoodPotential(ItemStack food) {
      if (food == null) {
         return 0.0;
      }

      int count = food.getCount();
      if (count <= 0) {
         return 0.0;
      }

      for (CollectMeatTask.CookableFoodTarget cookable : COOKABLE_FOODS) {
         if (food.getItem() == cookable.getRaw()) {
            assert ItemVer.getFoodComponent(cookable.getCooked()) != null;
            return count * ItemVer.getFoodComponent(cookable.getCooked()).getHunger();
         }
      }

      return 0.0;
   }

   private static double calculateFoodPotential(AltoClef mod) {
      double potentialFood = 0.0;

      for (ItemStack food : mod.getItemStorage().getItemStacksPlayerInventory(true)) {
         potentialFood += getFoodPotential(food);
      }

      AbstractContainerMenu screen = mod.getPlayer().containerMenu;
      if (screen instanceof SmokerMenu) {
         potentialFood += getFoodPotential(StorageHelper.getItemStackInSlot(SmokerSlot.INPUT_SLOT_MATERIALS));
         potentialFood += getFoodPotential(StorageHelper.getItemStackInSlot(SmokerSlot.OUTPUT_SLOT));
      }

      return potentialFood;
   }

   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      CollectFoodTask.blackListChickenJockeys(mod);
      if (this.smeltTask != null && this.smeltTask.isActive() && !this.smeltTask.isFinished()) {
         this.setDebugState("Cooking...");
         return this.smeltTask;
      }

      this.smeltTask = null;
      if (this.checkNewOptionsTimer.elapsed()) {
         this.checkNewOptionsTimer.reset();
         this.currentResourceTask = null;
      }

      if (this.currentResourceTask != null
         && this.currentResourceTask.isActive()
         && !this.currentResourceTask.isFinished()
         && !this.currentResourceTask.thisOrChildAreTimedOut()) {
         return this.currentResourceTask;
      }

      double potentialFood = calculateFoodPotential(mod);
      if (potentialFood >= this.unitsNeeded) {
         for (CollectMeatTask.CookableFoodTarget cookable : COOKABLE_FOODS) {
            int rawCount = mod.getItemStorage().getItemCount(cookable.getRaw());
            if (rawCount > 0) {
               int toSmelt = rawCount + mod.getItemStorage().getItemCount(cookable.getCooked());
               this.smeltTask = new SmeltInSmokerTask(new SmeltTarget(new ItemTarget(cookable.cookedFood, toSmelt), new ItemTarget(cookable.rawFood, rawCount)));
               this.smeltTask.ignoreMaterials();
               return this.smeltTask;
            }
         }
      } else {
         for (CollectMeatTask.CookableFoodTarget cookable : COOKABLE_FOODS) {
            Task t = this.pickupTaskOrNull(mod, cookable.getRaw(), 20.0);
            if (t == null) {
               t = this.pickupTaskOrNull(mod, cookable.getCooked(), 40.0);
            }

            if (t != null) {
               this.setDebugState("Picking up Cookable food");
               this.currentResourceTask = t;
               return this.currentResourceTask;
            }
         }

         double bestScore = 0.0;
         Entity bestEntity = null;
         Item bestRawFood = null;

         for (CollectMeatTask.CookableFoodTarget cookable : COOKABLE_FOODS) {
            if (mod.getEntityTracker().entityFound(cookable.mobToKill)) {
               Optional<Entity> nearest = mod.getEntityTracker().getClosestEntity(mod.getPlayer().position(), cookable.mobToKill);
               if (!nearest.isEmpty()) {
                  int hungerPerformance = cookable.getCookedUnits();
                  double sqDistance = nearest.get().distanceToSqr(mod.getPlayer());
                  double score = 100.0 * hungerPerformance / sqDistance;
                  if (score > bestScore) {
                     bestScore = score;
                     bestEntity = nearest.get();
                     bestRawFood = cookable.getRaw();
                  }
               }
            }
         }

         if (bestEntity != null) {
            this.setDebugState("Killing " + bestEntity.getType().getDescriptionId());
            Predicate<Entity> notBaby = entity -> entity instanceof LivingEntity livingEntity && !livingEntity.isBaby();
            this.currentResourceTask = this.killTaskOrNull(bestEntity, notBaby, bestRawFood);
            return this.currentResourceTask;
         }
      }

      for (Item raw : ItemHelper.RAW_FOODS) {
         if (mod.getItemStorage().hasItem(raw)) {
            Optional<Item> cooked = ItemHelper.getCookedFood(raw);
            if (cooked.isPresent()) {
               int targetCount = mod.getItemStorage().getItemCount(cooked.get()) + mod.getItemStorage().getItemCount(raw);
               this.smeltTask = new SmeltInSmokerTask(new SmeltTarget(new ItemTarget(cooked.get(), targetCount), new ItemTarget(raw, targetCount)));
               return this.smeltTask;
            }
         }
      }

      this.setDebugState("Searching...");
      return new TimeoutWanderTask();
   }

   private Task killTaskOrNull(Entity entity, Predicate<Entity> entityPredicate, Item itemToGrab) {
      return new KillAndLootTask(entity.getClass(), entityPredicate, new ItemTarget(itemToGrab, 1));
   }

   private Task pickupTaskOrNull(AltoClef mod, Item itemToGrab, double maxRange) {
      Optional<ItemEntity> nearestDrop = Optional.empty();
      if (mod.getEntityTracker().itemDropped(itemToGrab)) {
         nearestDrop = mod.getEntityTracker().getClosestItemDrop(mod.getPlayer().position(), itemToGrab);
      }

      return nearestDrop.isPresent() && nearestDrop.get().closerThan(mod.getPlayer(), maxRange)
         ? new PickupDroppedItemTask(new ItemTarget(itemToGrab), true)
         : null;
   }

   private Task pickupTaskOrNull(AltoClef mod, Item itemToGrab) {
      return this.pickupTaskOrNull(mod, itemToGrab, Double.POSITIVE_INFINITY);
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   public boolean isFinished() {
      return StorageHelper.calculateInventoryFoodScore() >= this.unitsNeeded && this.smeltTask == null;
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof CollectMeatTask task ? task.unitsNeeded == this.unitsNeeded : false;
   }

   @Override
   protected String toDebugString() {
      return "Collect " + this.unitsNeeded + " units of meat.";
   }

   public static class CookableFoodTarget {
      public String rawFood;
      public String cookedFood;
      public Class<?> mobToKill;

      public CookableFoodTarget(String rawFood, String cookedFood, Class<?> mobToKill) {
         this.rawFood = rawFood;
         this.cookedFood = cookedFood;
         this.mobToKill = mobToKill;
      }

      public CookableFoodTarget(String rawFood, Class<?> mobToKill) {
         this(rawFood, "cooked_" + rawFood, mobToKill);
      }

      public Item getRaw() {
         return ((Item[])Objects.requireNonNull(TaskCatalogue.getItemMatches(this.rawFood)))[0];
      }

      public Item getCooked() {
         return ((Item[])Objects.requireNonNull(TaskCatalogue.getItemMatches(this.cookedFood)))[0];
      }

      public int getCookedUnits() {
         assert ItemVer.getFoodComponent(this.getCooked()) != null;
         return ItemVer.getFoodComponent(this.getCooked()).getHunger();
      }
   }
}
