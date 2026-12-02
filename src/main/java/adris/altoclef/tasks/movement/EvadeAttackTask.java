package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.helpers.CombatPrediction;
import adris.altoclef.util.helpers.LookHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.PlayerSlot;
import adris.altoclef.util.slots.Slot;
import baritone.api.utils.input.Input;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class EvadeAttackTask extends Task {
   private CombatPrediction.Decision decision;
   private Input heldMovement;
   private InteractionHand ownedShieldHand;
   private int shieldPlayerId;
   private boolean ownsUseKey;

   public void setDecision(CombatPrediction.Decision decision) {
      this.decision = decision;
   }

   public boolean isShielding() {
      return this.isUsingOwnedShield(AltoClef.getInstance().getPlayer());
   }

   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      LocalPlayer player = mod.getPlayer();
      this.setDebugState("");
      if (this.decision == null || this.decision.action() == CombatPrediction.Action.STAY
         || !AltoClef.inGame() || !player.isAlive() || player.isSpectator() || player.isSleeping() || player.isHandsBusy()
         || mod.getController() == null || Minecraft.getInstance().gui.screen() != null) {
         this.releaseInputs(mod);
         return null;
      }

      mod.getClientBaritone().getPathingBehavior().requestPause();
      if (player.isSprinting()) {
         player.setSprinting(false);
      }

      LookHelper.lookAt(mod, this.decision.source());
      switch (this.decision.action()) {
         case SHIELD -> {
            this.releaseMovement(mod);
            this.holdShield(mod, player);
         }
         case LEFT -> this.dodge(mod, Input.MOVE_LEFT);
         case RIGHT -> this.dodge(mod, Input.MOVE_RIGHT);
         case BACK -> this.dodge(mod, Input.MOVE_BACK);
         case STAY -> this.releaseInputs(mod);
      }

      return null;
   }

   private void dodge(AltoClef mod, Input direction) {
      this.releaseShield(mod);
      if (this.heldMovement != direction) {
         this.releaseMovement(mod);
      }

      if (!mod.getInputControls().isHeldDown(direction)) {
         mod.getInputControls().hold(direction);
         this.heldMovement = direction;
      }
   }

   private void holdShield(AltoClef mod, LocalPlayer player) {
      if (!this.isUsingOwnedShield(player)) {
         this.releaseShield(mod);
         if (player.isUsingItem()) {
            this.setDebugState(player.isBlocking() ? "Shield active" : "Waiting for the current item use");
            return;
         }

         InteractionHand hand = getShieldHand(player);
         if (hand == null) {
            this.equipShield(mod, player);
            hand = getShieldHand(player);
         }

         if (hand == null) {
            this.setDebugState("Waiting for a shield");
            return;
         }

         mod.getController().useItem(player, hand);
         if (!isUsingShieldInHand(player, hand)) {
            this.setDebugState("Shield use did not start");
            return;
         }

         this.ownedShieldHand = hand;
         this.shieldPlayerId = player.getId();
         Debug.logInternal("Shield use started at client tick %d (%s, yaw %.1f)", player.tickCount, hand, player.getYRot());
      }

      KeyMapping useKey = Minecraft.getInstance().options.keyUse;
      if (!useKey.isDown()) {
         useKey.setDown(true);
         this.ownsUseKey = true;
      }
      this.setDebugState(player.isBlocking() ? "Shield active" : "Raising shield");
   }

   private void equipShield(AltoClef mod, LocalPlayer player) {
      Slot shieldSlot = this.decision.shieldSlot();
      if (shieldSlot instanceof PlayerSlot && player.containerMenu instanceof InventoryMenu && player.containerMenu.getCarried().isEmpty()
         && shieldSlot.getInventorySlot() >= 0 && shieldSlot.getInventorySlot() < Inventory.INVENTORY_SIZE
         && canUseShield(player, StorageHelper.getItemStackInSlot(shieldSlot))) {
         mod.getSlotHandler().clickSlot(shieldSlot, Inventory.SLOT_OFFHAND, ContainerInput.SWAP);
      }
   }

   private static InteractionHand getShieldHand(LocalPlayer player) {
      if (canUseShield(player, player.getOffhandItem())) {
         return InteractionHand.OFF_HAND;
      }

      return canUseShield(player, player.getMainHandItem()) ? InteractionHand.MAIN_HAND : null;
   }

   private static boolean canUseShield(LocalPlayer player, ItemStack stack) {
      return stack.is(Items.SHIELD) && stack.has(DataComponents.BLOCKS_ATTACKS) && !player.getCooldowns().isOnCooldown(stack);
   }

   private static boolean isUsingShieldInHand(LocalPlayer player, InteractionHand hand) {
      return player.isUsingItem() && player.getUsedItemHand() == hand && player.getUseItem().is(Items.SHIELD);
   }

   private boolean isUsingOwnedShield(LocalPlayer player) {
      return this.ownedShieldHand != null && player != null && player.getId() == this.shieldPlayerId
         && isUsingShieldInHand(player, this.ownedShieldHand);
   }

   private void releaseInputs(AltoClef mod) {
      this.releaseMovement(mod);
      this.releaseShield(mod);
   }

   private void releaseMovement(AltoClef mod) {
      if (this.heldMovement != null) {
         mod.getInputControls().release(this.heldMovement);
         this.heldMovement = null;
      }
   }

   private void releaseShield(AltoClef mod) {
      if (this.ownsUseKey) {
         Minecraft.getInstance().options.keyUse.setDown(false);
         this.ownsUseKey = false;
      }

      LocalPlayer player = mod.getPlayer();
      if (AltoClef.inGame() && this.isUsingOwnedShield(player) && mod.getController() != null) {
         Debug.logInternal("Shield released at client tick %d (%d ticks of use, blocking %b)",
            player.tickCount, player.getTicksUsingItem(), player.isBlocking());
         mod.getController().releaseUsingItem(player);
      } else if (player != null && this.ownedShieldHand != null && player.getId() == this.shieldPlayerId) {
         Debug.logInternal("Shield use ended at client tick %d", player.tickCount);
      }

      this.ownedShieldHand = null;
   }

   @Override
   protected void onStop(Task interruptTask) {
      this.releaseInputs(AltoClef.getInstance());
   }

   @Override
   protected boolean isEqual(Task other) {
      return this == other;
   }

   @Override
   protected String toDebugString() {
      return this.decision == null ? "Evading attack" : "Evading attack (" + this.decision.action() + ")";
   }
}
