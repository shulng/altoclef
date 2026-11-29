package adris.altoclef.tasks.resources;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.tasks.ResourceTask;
import adris.altoclef.tasks.entity.AbstractDoToEntityTask;
import adris.altoclef.tasks.movement.TimeoutWanderTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.EntityHelper;
import adris.altoclef.util.time.TimerGame;
import java.util.HashSet;
import java.util.Optional;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;

public class TradeWithPiglinsTask extends ResourceTask {
   private static final boolean AVOID_HOGLINS = true;
   private static final double HOGLIN_AVOID_TRADE_RADIUS = 64.0;
   private static final double TRADING_PIGLIN_TOO_FAR_AWAY = 72.0;
   private final int goldBuffer;
   private final Task tradeTask = new TradeWithPiglinsTask.PerformTradeWithPiglin();
   private Task goldTask = null;

   public TradeWithPiglinsTask(int goldBuffer, ItemTarget[] itemTargets) {
      super(itemTargets);
      this.goldBuffer = goldBuffer;
   }

   public TradeWithPiglinsTask(int goldBuffer, ItemTarget target) {
      super(target);
      this.goldBuffer = goldBuffer;
   }

   public TradeWithPiglinsTask(int goldBuffer, Item item, int targetCount) {
      super(item, targetCount);
      this.goldBuffer = goldBuffer;
   }

   @Override
   protected boolean shouldAvoidPickingUp(AltoClef mod) {
      return false;
   }

   @Override
   protected void onResourceStart(AltoClef mod) {
   }

   @Override
   protected Task onResourceTick(AltoClef mod) {
      if (this.goldTask != null && this.goldTask.isActive() && !this.goldTask.isFinished()) {
         this.setDebugState("Collecting gold");
         return this.goldTask;
      }

      if (!mod.getItemStorage().hasItem(Items.GOLD_INGOT)) {
         if (this.goldTask == null) {
            this.goldTask = TaskCatalogue.getItemTask(Items.GOLD_INGOT, this.goldBuffer);
         }

         return this.goldTask;
      } else if (!mod.getEntityTracker().entityFound(Piglin.class)) {
         this.setDebugState("Wandering");
         return new TimeoutWanderTask(false);
      } else {
         this.setDebugState("Trading with Piglin");
         return this.tradeTask;
      }
   }

   @Override
   protected void onResourceStop(AltoClef mod, Task interruptTask) {
   }

   @Override
   protected boolean isEqualResource(ResourceTask other) {
      return other instanceof TradeWithPiglinsTask;
   }

   @Override
   protected String toDebugStringName() {
      return "Trading with Piglins";
   }

   static class PerformTradeWithPiglin extends AbstractDoToEntityTask {
      private static final double PIGLIN_NEARBY_RADIUS = 10.0;
      private final TimerGame _barterTimeout = new TimerGame(2.0);
      private final TimerGame _intervalTimeout = new TimerGame(10.0);
      private final HashSet<Entity> _blacklisted = new HashSet<>();
      private Entity _currentlyBartering = null;

      public PerformTradeWithPiglin() {
         super(3.0);
      }

      @Override
      protected void onStart() {
         super.onStart();
         AltoClef mod = AltoClef.getInstance();
         mod.getBehaviour().push();
         mod.getBehaviour().addProtectedItems(Items.GOLD_INGOT);
         mod.getBehaviour().addForceFieldExclusion(entity -> entity instanceof Piglin ? !this._blacklisted.contains(entity) : false);
      }

      @Override
      protected void onStop(Task interruptTask) {
         super.onStop(interruptTask);
         AltoClef.getInstance().getBehaviour().pop();
      }

      @Override
      protected boolean isSubEqual(AbstractDoToEntityTask other) {
         return other instanceof TradeWithPiglinsTask.PerformTradeWithPiglin;
      }

      @Override
      protected Task onEntityInteract(AltoClef mod, Entity entity) {
         if (this._intervalTimeout.elapsed()) {
            this._barterTimeout.reset();
            this._intervalTimeout.reset();
         }

         if (EntityHelper.isTradingPiglin(this._currentlyBartering)) {
            this._barterTimeout.reset();
         }

         if (!entity.equals(this._currentlyBartering)) {
            this._currentlyBartering = entity;
            this._barterTimeout.reset();
         }

         if (this._barterTimeout.elapsed()) {
            Debug.logMessage("Failed bartering with current piglin, blacklisting.");
            this._blacklisted.add(this._currentlyBartering);
            this._barterTimeout.reset();
            this._currentlyBartering = null;
            return null;
         }

         if (this._currentlyBartering != null && !EntityHelper.isTradingPiglin(this._currentlyBartering)) {
            Optional<Entity> closestHoglin = mod.getEntityTracker().getClosestEntity(this._currentlyBartering.position(), Hoglin.class);
            if (closestHoglin.isPresent() && closestHoglin.get().closerThan(entity, 64.0)) {
               Debug.logMessage("Aborting further trading because a hoglin showed up");
               this._blacklisted.add(this._currentlyBartering);
               this._barterTimeout.reset();
               this._currentlyBartering = null;
            }
         }

         this.setDebugState("Trading with piglin");
         if (mod.getSlotHandler().forceEquipItem(Items.GOLD_INGOT)) {
            mod.getController().interact(mod.getPlayer(), entity, new EntityHitResult(entity), InteractionHand.MAIN_HAND);
            this._intervalTimeout.reset();
         }

         return null;
      }

      @Override
      protected Optional<Entity> getEntityTarget(AltoClef mod) {
         Optional<Entity> found = mod.getEntityTracker()
            .getClosestEntity(
               mod.getPlayer().position(),
               entity -> {
                  if (!this._blacklisted.contains(entity)
                     && !EntityHelper.isTradingPiglin(entity)
                     && (!(entity instanceof LivingEntity) || !((LivingEntity)entity).isBaby())
                     && (this._currentlyBartering == null || entity.closerThan(this._currentlyBartering, 10.0))) {
                     Optional<Entity> closestHoglin = mod.getEntityTracker().getClosestEntity(entity.position(), Hoglin.class);
                     return closestHoglin.isEmpty() || !closestHoglin.get().closerThan(entity, 64.0);
                  } else {
                     return false;
                  }
               },
               Piglin.class
            );
         if (found.isEmpty()) {
            if (this._currentlyBartering != null && (this._blacklisted.contains(this._currentlyBartering) || !this._currentlyBartering.isAlive())) {
               this._currentlyBartering = null;
            }

            found = Optional.ofNullable(this._currentlyBartering);
         }

         return found;
      }

      @Override
      protected String toDebugString() {
         return "Trading with piglin";
      }
   }
}
