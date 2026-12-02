package adris.altoclef.control;

import adris.altoclef.AltoClef;
import adris.altoclef.eventbus.EventBus;
import adris.altoclef.eventbus.events.BlockBreakingCancelEvent;
import adris.altoclef.eventbus.events.BlockBreakingEvent;
import adris.altoclef.util.helpers.LookHelper;
import java.util.Optional;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class PlayerExtraController {
   private final AltoClef mod;
   private BlockPos blockBreakPos;
   private double blockBreakProgress;
   private int lastMeleeAttackerId;
   private int lastMeleeAttackTick = Integer.MIN_VALUE;

   public PlayerExtraController(AltoClef mod) {
      this.mod = mod;
      EventBus.subscribe(BlockBreakingEvent.class, evt -> this.onBlockBreak(evt.blockPos, evt.progress));
      EventBus.subscribe(BlockBreakingCancelEvent.class, evt -> this.onBlockStopBreaking());
   }

   private void onBlockBreak(BlockPos pos, double progress) {
      this.blockBreakPos = pos;
      this.blockBreakProgress = progress;
   }

   private void onBlockStopBreaking() {
      this.blockBreakPos = null;
      this.blockBreakProgress = 0.0;
   }

   public BlockPos getBreakingBlockPos() {
      return this.blockBreakPos;
   }

   public boolean isBreakingBlock() {
      return this.blockBreakPos != null;
   }

   public double getBreakingBlockProgress() {
      return this.blockBreakProgress;
   }

   public boolean inRange(Entity entity) {
      return entity.closerThan(this.mod.getPlayer(), this.mod.getModSettings().getEntityReachRange());
   }

   public void attack(Entity entity) {
      if (this.inRange(entity)) {
         this.mod.getController().attack(this.mod.getPlayer(), entity);
         this.mod.getPlayer().swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
      }
   }

   public double getMeleeReach() {
      LocalPlayer player = this.mod.getPlayer();
      float weaponReach = player.getAttackRangeWith(player.getMainHandItem()).effectiveMaxRange(player);
      return Math.min(this.mod.getModSettings().getEntityReachRange(), weaponReach);
   }

   public Optional<Vec3> getMeleeAttackPoint(Entity entity) {
      LocalPlayer player = this.mod.getPlayer();
      if (player == null || entity == null || entity == player || entity.level() != player.level() || !entity.isAlive() || !entity.isAttackable()) {
         return Optional.empty();
      }

      AABB bounds = entity.getBoundingBox();
      Vec3 eyes = player.getEyePosition();
      double configuredReach = this.mod.getModSettings().getEntityReachRange();
      AttackRange attackRange = player.getAttackRangeWith(player.getMainHandItem());
      if (bounds.distanceToSqr(eyes) > configuredReach * configuredReach || !attackRange.isInRange(player, bounds, 0.0)) {
         return Optional.empty();
      }

      Vec3 center = bounds.getCenter();
      double margin = bounds.getYsize() * 0.1;
      Vec3 eyeLevel = new Vec3(center.x, Mth.clamp(eyes.y, bounds.minY + margin, bounds.maxY - margin), center.z);
      if (canAimAt(player, eyes, eyeLevel, bounds, attackRange, configuredReach)) {
         return Optional.of(eyeLevel);
      }

      if (!center.equals(eyeLevel) && canAimAt(player, eyes, center, bounds, attackRange, configuredReach)) {
         return Optional.of(center);
      }

      return Optional.empty();
   }

   private static boolean canAimAt(LocalPlayer player, Vec3 eyes, Vec3 aim, AABB bounds, AttackRange attackRange, double configuredReach) {
      if (eyes.equals(aim)) {
         return false;
      }

      Vec3 hit = bounds.contains(eyes) ? eyes : bounds.clip(eyes, aim).orElse(aim);
      return eyes.distanceToSqr(hit) <= configuredReach * configuredReach
         && attackRange.isInRange(player, hit)
         && player.level().clip(new ClipContext(eyes, hit, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
   }

   public boolean canMeleeAttack(boolean requireFullStrength) {
      LocalPlayer player = this.mod.getPlayer();
      if (player == null || player.isSpectator() || player.isHandsBusy() || player.isUsingItem()) {
         return false;
      }

      ItemStack weapon = player.getMainHandItem();
      return (this.lastMeleeAttackerId != player.getId() || this.lastMeleeAttackTick != player.tickCount)
         && (!requireFullStrength || player.getAttackStrengthScale(0.0F) >= 1.0F)
         && !weapon.has(DataComponents.PIERCING_WEAPON)
         && !player.cannotAttackWithItem(weapon, 0);
   }

   public boolean attackMelee(Entity entity, Vec3 attackPoint, boolean requireFullStrength) {
      if (!this.canMeleeAttack(requireFullStrength) || !entity.isAlive()) {
         return false;
      }

      LocalPlayer player = this.mod.getPlayer();
      LookHelper.lookAt(this.mod, attackPoint);
      if (entity instanceof LargeFireball) {
         player.connection.send(new ServerboundMovePlayerPacket.Rot(player.getYRot(), player.getXRot(), player.onGround(), player.horizontalCollision));
      }
      SwingAnimation animation = player.getMainHandItem().getAttackAnimation();
      this.mod.getController().attack(player, entity);
      this.lastMeleeAttackerId = player.getId();
      this.lastMeleeAttackTick = player.tickCount;
      player.swing(InteractionHand.MAIN_HAND, animation, false);
      return true;
   }
}
