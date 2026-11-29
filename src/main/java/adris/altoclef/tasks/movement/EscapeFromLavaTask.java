package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.multiversion.FoodComponentWrapper;
import adris.altoclef.multiversion.item.ItemVer;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.helpers.LookHelper;
import adris.altoclef.util.progresscheck.MovementProgressChecker;
import baritone.api.pathing.goals.Goal;
import baritone.api.utils.Rotation;
import baritone.api.utils.input.Input;
import baritone.pathing.movement.MovementHelper;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public class EscapeFromLavaTask extends CustomBaritoneGoalTask {
   private final float strength;
   private int ticks = 0;
   private final Predicate<BlockPos> avoidPlacingRiskyBlock;

   public EscapeFromLavaTask(AltoClef mod, float strength) {
      this.strength = strength;
      this.avoidPlacingRiskyBlock = blockPos -> mod.getPlayer().getBoundingBox().intersects(new AABB(blockPos))
         && (mod.getWorld().getBlockState(mod.getPlayer().blockPosition().below()).getBlock() == Blocks.LAVA || mod.getPlayer().isInLava());
   }

   public EscapeFromLavaTask(AltoClef mod) {
      this(mod, 100.0F);
   }

   @Override
   protected void onStart() {
      AltoClef mod = AltoClef.getInstance();
      mod.getBehaviour().push();
      mod.getClientBaritone().getExploreProcess().onLostControl();
      mod.getClientBaritone().getCustomGoalProcess().onLostControl();
      mod.getBehaviour().allowSwimThroughLava(true);
      mod.getBehaviour().setBlockPlacePenalty(0.0);
      mod.getBehaviour().setBlockBreakAdditionalPenalty(0.0);
      this.checker = new MovementProgressChecker(Integer.MAX_VALUE);
      mod.getExtraBaritoneSettings().avoidBlockPlace(this.avoidPlacingRiskyBlock);
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      mod.getInputControls().hold(Input.JUMP);
      mod.getInputControls().hold(Input.SPRINT);
      Optional<Item> food = this.calculateFood(mod);
      if (food.isPresent() && mod.getPlayer().getFoodData().getFoodLevel() < 20) {
         if (mod.getPlayer().isBlocking()) {
            mod.log("want to eat, trying to stop shielding...");
            mod.getInputControls().release(Input.CLICK_RIGHT);
         } else {
            mod.getSlotHandler().forceEquipItem(new Item[]{food.get()}, true);
            mod.getInputControls().hold(Input.CLICK_RIGHT);
         }
      }

      if (mod.getPlayer().isInLava() || mod.getWorld().getBlockState(mod.getPlayer().blockPosition().below()).getBlock() == Blocks.LAVA) {
         this.setDebugState("run away from lava");
         BlockPos steppingPos = mod.getPlayer().getBlockPosBelowThatAffectsMyMovement();
         if (!mod.getWorld().getBlockState(steppingPos.east()).getBlock().equals(Blocks.LAVA)
            || !mod.getWorld().getBlockState(steppingPos.west()).getBlock().equals(Blocks.LAVA)
            || !mod.getWorld().getBlockState(steppingPos.south()).getBlock().equals(Blocks.LAVA)
            || !mod.getWorld().getBlockState(steppingPos.north()).getBlock().equals(Blocks.LAVA)
            || !mod.getWorld().getBlockState(steppingPos.east().north()).getBlock().equals(Blocks.LAVA)
            || !mod.getWorld().getBlockState(steppingPos.east().south()).getBlock().equals(Blocks.LAVA)
            || !mod.getWorld().getBlockState(steppingPos.west().north()).getBlock().equals(Blocks.LAVA)
            || !mod.getWorld().getBlockState(steppingPos.west().south()).getBlock().equals(Blocks.LAVA)) {
            return super.onTick();
         }

         if (mod.getPlayer().isBlocking()) {
            mod.log("want to place block, trying to stop shielding...");
            mod.getInputControls().release(Input.CLICK_RIGHT);
         }

         for (float pitch = 25.0F; pitch < 90.0F; pitch++) {
            for (float yaw = -180.0F; yaw < 180.0F; yaw++) {
               HitResult result = this.raycast(mod, 4.0, pitch, yaw);
               if (result.getType() == Type.BLOCK) {
                  BlockHitResult blockHitResult = (BlockHitResult)result;
                  BlockPos pos = blockHitResult.getBlockPos();
                  if (pos.getY() <= mod.getPlayer().getBlockPosBelowThatAffectsMyMovement().getY()) {
                     Direction facing = blockHitResult.getDirection();
                     if (facing != Direction.UP) {
                        LookHelper.lookAt(new Rotation(yaw, pitch));
                        if (mod.getItemStorage().hasItem(Items.NETHERRACK)) {
                           mod.getSlotHandler().forceEquipItem(Items.NETHERRACK);
                        } else {
                           List<Item> throwaways = (List<Item>)mod.getClientBaritoneSettings().acceptableThrowawayItems.value;
                           mod.getSlotHandler().forceEquipItem(throwaways.toArray(Item[]::new));
                        }

                        mod.log(pos + "");
                        mod.log(facing + "");
                        mod.getInputControls().tryPress(Input.CLICK_RIGHT);
                        return null;
                     }
                  }
               }
            }
         }
      }

      return super.onTick();
   }

   private Optional<Item> calculateFood(AltoClef mod) {
      Item bestFood = null;
      double bestFoodScore = Double.NEGATIVE_INFINITY;
      LocalPlayer player = mod.getPlayer();
      float hunger = player != null ? player.getFoodData().getFoodLevel() : 20.0F;
      float saturation = player != null ? player.getFoodData().getSaturationLevel() : 20.0F;

      for (ItemStack stack : mod.getItemStorage().getItemStacksPlayerInventory(true)) {
         if (ItemVer.isFood(stack) && stack.getItem() != Items.SPIDER_EYE) {
            float score = getScore(stack, hunger, saturation);
            if (score > bestFoodScore) {
               bestFoodScore = score;
               bestFood = stack.getItem();
            }
         }
      }

      return Optional.ofNullable(bestFood);
   }

   private static float getScore(ItemStack stack, float hunger, float saturation) {
      FoodComponentWrapper food = ItemVer.getFoodComponent(stack.getItem());
      assert food != null;
      float hungerIfEaten = Math.min(hunger + food.getHunger(), 20.0F);
      float saturationIfEaten = Math.min(hungerIfEaten, saturation + food.getSaturationModifier());
      float gainedSaturation = saturationIfEaten - saturation;
      float hungerNotFilled = 20.0F - hungerIfEaten;
      float saturationGoodScore = gainedSaturation * 10.0F;
      float hungerNotFilledPenalty = hungerNotFilled * 2.0F;
      float score = saturationGoodScore - hungerNotFilledPenalty;
      if (stack.getItem() == Items.ROTTEN_FLESH) {
         score = 0.0F;
      }

      return score;
   }

   public HitResult raycast(AltoClef mod, double maxDistance, float pitch, float yaw) {
      Vec3 cameraPos = mod.getPlayer().getEyePosition(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
      Vec3 rotationVector = this.getRotationVector(pitch, yaw);
      Vec3 vec3d3 = cameraPos.add(rotationVector.x * maxDistance, rotationVector.y * maxDistance, rotationVector.z * maxDistance);
      return mod.getPlayer().level().clip(new ClipContext(cameraPos, vec3d3, Block.OUTLINE, Fluid.NONE, mod.getPlayer()));
   }

   protected final Vec3 getRotationVector(float pitch, float yaw) {
      float f = pitch * (float) (Math.PI / 180.0);
      float g = -yaw * (float) (Math.PI / 180.0);
      float h = Mth.cos(g);
      float i = Mth.sin(g);
      float j = Mth.cos(f);
      float k = Mth.sin(f);
      return new Vec3(i * j, -k, h * j);
   }

   @Override
   protected void onStop(Task interruptTask) {
      AltoClef mod = AltoClef.getInstance();
      mod.getBehaviour().pop();
      mod.getInputControls().release(Input.JUMP);
      mod.getInputControls().release(Input.SPRINT);
      mod.getInputControls().release(Input.CLICK_RIGHT);
      synchronized (mod.getExtraBaritoneSettings().getPlaceMutex()) {
         mod.getExtraBaritoneSettings().getPlaceAvoiders().remove(this.avoidPlacingRiskyBlock);
      }
   }

   @Override
   protected Goal newGoal(AltoClef mod) {
      return new EscapeFromLavaTask.EscapeFromLavaGoal();
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof EscapeFromLavaTask;
   }

   @Override
   public boolean isFinished() {
      LocalPlayer player = AltoClef.getInstance().getPlayer();
      return !player.isInLava() && !player.isOnFire();
   }

   @Override
   protected String toDebugString() {
      return "Escaping lava";
   }

   private class EscapeFromLavaGoal implements Goal {
      private static boolean isLava(int x, int y, int z) {
         return Minecraft.getInstance().level == null ? false : MovementHelper.isLava(Minecraft.getInstance().level.getBlockState(new BlockPos(x, y, z)));
      }

      private static boolean isLavaAdjacent(int x, int y, int z) {
         return isLava(x + 1, y, z)
            || isLava(x - 1, y, z)
            || isLava(x, y, z + 1)
            || isLava(x, y, z - 1)
            || isLava(x + 1, y, z - 1)
            || isLava(x + 1, y, z + 1)
            || isLava(x - 1, y, z - 1)
            || isLava(x - 1, y, z + 1);
      }

      private static boolean isWater(int x, int y, int z) {
         return Minecraft.getInstance().level == null ? false : MovementHelper.isWater(Minecraft.getInstance().level.getBlockState(new BlockPos(x, y, z)));
      }

      public boolean isInGoal(int x, int y, int z) {
         return !isLava(x, y, z) && !isLavaAdjacent(x, y, z);
      }

      public double heuristic(int x, int y, int z) {
         if (isLava(x, y, z)) {
            return EscapeFromLavaTask.this.strength;
         } else if (isLavaAdjacent(x, y, z)) {
            return EscapeFromLavaTask.this.strength * 0.5F;
         } else {
            return isWater(x, y, z) ? -100.0 : 0.0;
         }
      }
   }
}
