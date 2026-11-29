package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.helpers.LookHelper;
import adris.altoclef.util.helpers.ProjectileHelper;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.time.TimerGame;
import baritone.api.utils.Rotation;
import baritone.api.utils.input.Input;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class ThrowEnderPearlSimpleProjectileTask extends Task {
   private final TimerGame _thrownTimer = new TimerGame(5.0);
   private final BlockPos _target;
   private boolean _thrown = false;

   public ThrowEnderPearlSimpleProjectileTask(BlockPos target) {
      this._target = target;
   }

   private static boolean cleanThrow(AltoClef mod, float yaw, float pitch) {
      Rotation rotation = new Rotation(yaw, -1.0F * pitch);
      float range = 3.0F;
      Vec3 delta = LookHelper.toVec3d(rotation).scale(range);
      Vec3 start = LookHelper.getCameraPos(mod);
      return LookHelper.cleanLineOfSight(start.add(delta), range);
   }

   private static Rotation calculateThrowLook(AltoClef mod, BlockPos end) {
      Vec3 start = ProjectileHelper.getThrowOrigin(mod.getPlayer());
      Vec3 endCenter = WorldHelper.toVec3d(end);
      double gravity = 0.03;
      double speed = 1.5;
      float yaw = LookHelper.getLookRotation(mod, end).getYaw();
      double flatDistance = WorldHelper.distanceXZ(start, endCenter);
      double[] pitches = ProjectileHelper.calculateAnglesForSimpleProjectileMotion(start.y - endCenter.y, flatDistance, speed, gravity);
      double pitch = cleanThrow(mod, yaw, (float)pitches[0]) ? pitches[0] : pitches[1];
      return new Rotation(yaw, -1.0F * (float)pitch);
   }

   @Override
   protected void onStart() {
      this._thrownTimer.forceElapse();
      this._thrown = false;
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (mod.getEntityTracker().entityFound(ThrownEnderpearl.class)) {
         this._thrownTimer.reset();
      }

      if (this._thrownTimer.elapsed() && mod.getSlotHandler().forceEquipItem(Items.ENDER_PEARL)) {
         Rotation lookTarget = calculateThrowLook(mod, this._target);
         LookHelper.lookAt(lookTarget);
         if (LookHelper.isLookingAt(mod, lookTarget)) {
            mod.getInputControls().tryPress(Input.CLICK_RIGHT);
            this._thrown = true;
            this._thrownTimer.reset();
         }
      }

      return null;
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   public boolean isFinished() {
      return this._thrown && this._thrownTimer.elapsed() || !this._thrown && !AltoClef.getInstance().getItemStorage().hasItem(Items.ENDER_PEARL);
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof ThrowEnderPearlSimpleProjectileTask task ? task._target.equals(this._target) : false;
   }

   @Override
   protected String toDebugString() {
      return "Simple Ender Pearling to " + this._target;
   }
}
