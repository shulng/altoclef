package adris.altoclef;

import adris.altoclef.util.slots.Slot;
import baritone.altoclef.AltoClefSettings;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import adris.altoclef.util.Tuple;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.state.BlockState;

public class BotBehaviour {
   private final AltoClef mod;
   Deque<BotBehaviour.State> states = new ArrayDeque<>();

   public BotBehaviour(AltoClef mod) {
      this.mod = mod;
      this.push();
   }

   public boolean shouldEscapeLava() {
      return this.current().escapeLava;
   }

   public void setEscapeLava(boolean allow) {
      this.current().escapeLava = allow;
      this.current().applyState();
   }

   public void setFollowDistance(double distance) {
      this.current().followOffsetDistance = distance;
      this.current().applyState();
   }

   public void setMineScanDroppedItems(boolean value) {
      this.current().mineScanDroppedItems = value;
      this.current().applyState();
   }

   public boolean exclusivelyMineLogs() {
      return this.current().exclusivelyMineLogs;
   }

   public void setExclusivelyMineLogs(boolean value) {
      this.current().exclusivelyMineLogs = value;
      this.current().applyState();
   }

   public boolean shouldExcludeFromForcefield(Entity entity) {
      if (!this.current().excludeFromForceField.isEmpty()) {
         for (Predicate<Entity> pred : this.current().excludeFromForceField) {
            if (pred.test(entity)) {
               return true;
            }
         }
      }

      return false;
   }

   public void addForceFieldExclusion(Predicate<Entity> pred) {
      this.current().excludeFromForceField.add(pred);
   }

   public List<Tuple<Slot, Predicate<ItemStack>>> getConversionSlots() {
      return this.current().conversionSlots;
   }

   public void markSlotAsConversionSlot(Slot slot, Predicate<ItemStack> itemBelongsHere) {
      this.current().conversionSlots.add(new Tuple(slot, itemBelongsHere));
   }

   public void avoidBlockBreaking(BlockPos pos) {
      this.current().blocksToAvoidBreaking.add(pos);
      this.current().applyState();
   }

   public void avoidBlockBreaking(Predicate<BlockPos> pred) {
      this.current().toAvoidBreaking.add(pred);
      this.current().applyState();
   }

   public void avoidBlockPlacing(Predicate<BlockPos> pred) {
      this.current().toAvoidPlacing.add(pred);
      this.current().applyState();
   }

   public void allowWalkingOn(Predicate<BlockPos> pred) {
      this.current().allowWalking.add(pred);
      this.current().applyState();
   }

   public void avoidWalkingThrough(Predicate<BlockPos> pred) {
      this.current().avoidWalkingThrough.add(pred);
      this.current().applyState();
   }

   public void forceUseTool(BiPredicate<BlockState, ItemStack> pred) {
      this.current().forceUseTools.add(pred);
      this.current().applyState();
   }

   public void setRayTracingFluidHandling(Fluid fluidHandling) {
      this.current().rayFluidHandling = fluidHandling;
      this.current().applyState();
   }

   public Fluid getRayTracingFluidHandling() {
      return this.current().rayFluidHandling;
   }

   public void setAllowWalkThroughFlowingWater(boolean value) {
      this.current()._allowWalkThroughFlowingWater = value;
      this.current().applyState();
   }

   public void setPauseOnLostFocus(boolean pauseOnLostFocus) {
      this.current().pauseOnLostFocus = pauseOnLostFocus;
      this.current().applyState();
   }

   public void addProtectedItems(Item... items) {
      Collections.addAll(this.current().protectedItems, items);
      this.current().applyState();
   }

   public void removeProtectedItems(Item... items) {
      this.current().protectedItems.removeAll(Arrays.asList(items));
      this.current().applyState();
   }

   public boolean isProtected(Item item) {
      return this.current().protectedItems.contains(item);
   }

   public boolean shouldForceFieldPlayers() {
      return this.current().forceFieldPlayers;
   }

   public void setForceFieldPlayers(boolean forceFieldPlayers) {
      this.current().forceFieldPlayers = forceFieldPlayers;
   }

   public void allowSwimThroughLava(boolean allow) {
      this.current().swimThroughLava = allow;
      this.current().applyState();
   }

   public void setPreferredStairs(boolean allow) {
      this.current().applyState();
   }

   public void setAllowDiagonalAscend(boolean allow) {
      this.current().allowDiagonalAscend = allow;
      this.current().applyState();
   }

   public void setBlockPlacePenalty(double penalty) {
      this.current().blockPlacePenalty = penalty;
      this.current().applyState();
   }

   public void setBlockBreakAdditionalPenalty(double penalty) {
      this.current().blockBreakAdditionalPenalty = penalty;
      this.current().applyState();
   }

   public void avoidDodgingProjectile(Predicate<Entity> whenToDodge) {
      this.current().avoidDodgingProjectile.add(whenToDodge);
   }

   public void addGlobalHeuristic(BiFunction<Double, BlockPos, Double> heuristic) {
      this.current().globalHeuristics.add(heuristic);
      this.current().applyState();
   }

   public boolean shouldAvoidDodgingProjectile(Entity entity) {
      if (!this.current().avoidDodgingProjectile.isEmpty()) {
         for (Predicate<Entity> test : this.current().avoidDodgingProjectile) {
            if (test.test(entity)) {
               return true;
            }
         }
      }

      return false;
   }

   public void push() {
      if (this.states.isEmpty()) {
         this.states.push(new BotBehaviour.State());
      } else {
         this.states.push(new BotBehaviour.State(this.current()));
      }
   }

   public void push(BotBehaviour.State customState) {
      this.states.push(customState);
   }

   public BotBehaviour.State pop() {
      if (this.states.isEmpty()) {
         Debug.logError("State stack is empty. This shouldn't be happening.");
         return null;
      } else {
         BotBehaviour.State popped = this.states.pop();
         if (this.states.isEmpty()) {
            Debug.logError("State stack is empty after pop. This shouldn't be happening.");
            return null;
         } else {
            this.states.peek().applyState();
            return popped;
         }
      }
   }

   private BotBehaviour.State current() {
      if (this.states.isEmpty()) {
         Debug.logError("STATE EMPTY, UNEMPTIED!");
         this.push();
      }

      return this.states.peek();
   }

   private class State {
      public double followOffsetDistance;
      public HashSet<Item> protectedItems = new HashSet<>();
      public boolean mineScanDroppedItems;
      public boolean swimThroughLava;
      public boolean allowDiagonalAscend;
      public double blockPlacePenalty;
      public double blockBreakAdditionalPenalty;
      public boolean exclusivelyMineLogs;
      public boolean forceFieldPlayers;
      public List<Predicate<Entity>> avoidDodgingProjectile = new ArrayList<>();
      public List<Predicate<Entity>> excludeFromForceField = new ArrayList<>();
      public List<Tuple<Slot, Predicate<ItemStack>>> conversionSlots = new ArrayList<>();
      public HashSet<BlockPos> blocksToAvoidBreaking = new HashSet<>();
      public List<Predicate<BlockPos>> toAvoidBreaking = new ArrayList<>();
      public List<Predicate<BlockPos>> toAvoidPlacing = new ArrayList<>();
      public List<Predicate<BlockPos>> allowWalking = new ArrayList<>();
      public List<Predicate<BlockPos>> avoidWalkingThrough = new ArrayList<>();
      public List<BiPredicate<BlockState, ItemStack>> forceUseTools = new ArrayList<>();
      public List<BiFunction<Double, BlockPos, Double>> globalHeuristics = new ArrayList<>();
      public boolean _allowWalkThroughFlowingWater = false;
      public boolean pauseOnLostFocus = true;
      public Fluid rayFluidHandling = Fluid.NONE;
      public boolean escapeLava = true;

      public State() {
         this(null);
      }

      public State(BotBehaviour.State toCopy) {
         this.readState(BotBehaviour.this.mod.getClientBaritoneSettings());
         this.readExtraState(BotBehaviour.this.mod.getExtraBaritoneSettings());
         this.readMinecraftState();
         if (toCopy != null) {
            this.exclusivelyMineLogs = toCopy.exclusivelyMineLogs;
            this.avoidDodgingProjectile.addAll(toCopy.avoidDodgingProjectile);
            this.excludeFromForceField.addAll(toCopy.excludeFromForceField);
            this.conversionSlots.addAll(toCopy.conversionSlots);
            this.forceFieldPlayers = toCopy.forceFieldPlayers;
            this.escapeLava = toCopy.escapeLava;
            this.rayFluidHandling = toCopy.rayFluidHandling;
         }
      }

      public void applyState() {
         this.applyState(BotBehaviour.this.mod.getClientBaritoneSettings(), BotBehaviour.this.mod.getExtraBaritoneSettings());
      }

      private void readState(baritone.api.Settings s) {
         this.followOffsetDistance = (Double)s.followOffsetDistance.value;
         this.mineScanDroppedItems = (Boolean)s.mineScanDroppedItems.value;
         this.swimThroughLava = (Boolean)s.assumeWalkOnLava.value;
         this.allowDiagonalAscend = (Boolean)s.allowDiagonalAscend.value;
         this.blockPlacePenalty = (Double)s.blockPlacementPenalty.value;
         this.blockBreakAdditionalPenalty = (Double)s.blockBreakAdditionalPenalty.value;
      }

      private void readExtraState(AltoClefSettings settings) {
         synchronized (settings.getBreakMutex()) {
            synchronized (settings.getPlaceMutex()) {
               this.blocksToAvoidBreaking = new HashSet<>(settings.getBlocksToAvoidBreaking());
               this.toAvoidBreaking = new ArrayList<>(settings.getBreakAvoiders());
               this.toAvoidPlacing = new ArrayList<>(settings.getPlaceAvoiders());
               this.protectedItems = new HashSet<>(settings.getProtectedItems());
               synchronized (settings.getPropertiesMutex()) {
                  this.allowWalking = new ArrayList<>(settings.getForceWalkOnPredicates());
                  this.avoidWalkingThrough = new ArrayList<>(settings.getForceAvoidWalkThroughPredicates());
                  this.forceUseTools = new ArrayList<>(settings.getForceUseToolPredicates());
               }
            }
         }

         synchronized (settings.getGlobalHeuristicMutex()) {
            this.globalHeuristics = new ArrayList<>(settings.getGlobalHeuristics());
         }

         this._allowWalkThroughFlowingWater = settings.isFlowingWaterPassAllowed();
      }

      private void readMinecraftState() {
         this.pauseOnLostFocus = Minecraft.getInstance().options.pauseOnLostFocus;
      }

      private void applyState(baritone.api.Settings s, AltoClefSettings sa) {
         s.followOffsetDistance.value = this.followOffsetDistance;
         s.mineScanDroppedItems.value = this.mineScanDroppedItems;
         s.allowDiagonalAscend.value = this.allowDiagonalAscend;
         s.blockPlacementPenalty.value = this.blockPlacePenalty;
         s.blockBreakAdditionalPenalty.value = this.blockBreakAdditionalPenalty;
         synchronized (sa.getBreakMutex()) {
            synchronized (sa.getPlaceMutex()) {
               sa.getBreakAvoiders().clear();
               sa.getBreakAvoiders().addAll(this.toAvoidBreaking);
               sa.getBlocksToAvoidBreaking().clear();
               sa.getBlocksToAvoidBreaking().addAll(this.blocksToAvoidBreaking);
               sa.getPlaceAvoiders().clear();
               sa.getPlaceAvoiders().addAll(this.toAvoidPlacing);
               sa.getProtectedItems().clear();
               sa.getProtectedItems().addAll(this.protectedItems);
               synchronized (sa.getPropertiesMutex()) {
                  sa.getForceWalkOnPredicates().clear();
                  sa.getForceWalkOnPredicates().addAll(this.allowWalking);
                  sa.getForceAvoidWalkThroughPredicates().clear();
                  sa.getForceAvoidWalkThroughPredicates().addAll(this.avoidWalkingThrough);
                  sa.getForceUseToolPredicates().clear();
                  sa.getForceUseToolPredicates().addAll(this.forceUseTools);
               }
            }
         }

         synchronized (sa.getGlobalHeuristicMutex()) {
            sa.getGlobalHeuristics().clear();
            sa.getGlobalHeuristics().addAll(this.globalHeuristics);
         }

         sa.setFlowingWaterPass(this._allowWalkThroughFlowingWater);
         sa.allowSwimThroughLava(this.swimThroughLava);
         Minecraft.getInstance().options.pauseOnLostFocus = this.pauseOnLostFocus;
      }
   }
}
