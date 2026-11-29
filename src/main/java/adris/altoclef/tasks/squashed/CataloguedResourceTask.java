package adris.altoclef.tasks.squashed;

import adris.altoclef.AltoClef;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.tasks.ResourceTask;
import adris.altoclef.tasks.container.CraftInTableTask;
import adris.altoclef.tasks.container.UpgradeInSmithingTableTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.StorageHelper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.ArrayUtils;

public class CataloguedResourceTask extends ResourceTask {
   private final CataloguedResourceTask.TaskSquasher squasher = new CataloguedResourceTask.TaskSquasher();
   private final ItemTarget[] targets;
   private final List<ResourceTask> tasksToComplete;

   public CataloguedResourceTask(boolean squash, ItemTarget... targets) {
      super(targets);
      this.targets = targets;
      this.tasksToComplete = new ArrayList<>(targets.length);

      for (ItemTarget target : targets) {
         if (target != null) {
            this.tasksToComplete.add(TaskCatalogue.getItemTask(target));
         }
      }

      if (squash) {
         this.squashTasks(this.tasksToComplete);
      }
   }

   public CataloguedResourceTask(ItemTarget... targets) {
      this(true, targets);
   }

   @Override
   protected void onResourceStart(AltoClef mod) {
   }

   @Override
   protected Task onResourceTick(AltoClef mod) {
      for (ResourceTask task : this.tasksToComplete) {
         for (ItemTarget target : task.getItemTargets()) {
            if (!StorageHelper.itemTargetsMetInventory(target)) {
               return task;
            }
         }
      }

      return null;
   }

   @Override
   public boolean isFinished() {
      for (ResourceTask task : this.tasksToComplete) {
         for (ItemTarget target : task.getItemTargets()) {
            if (!StorageHelper.itemTargetsMetInventory(target)) {
               return false;
            }
         }
      }

      return true;
   }

   @Override
   protected boolean shouldAvoidPickingUp(AltoClef mod) {
      return false;
   }

   @Override
   protected void onResourceStop(AltoClef mod, Task interruptTask) {
   }

   @Override
   protected boolean isEqualResource(ResourceTask other) {
      return other instanceof CataloguedResourceTask task ? Arrays.equals(task.targets, this.targets) : false;
   }

   @Override
   protected String toDebugStringName() {
      return "Get catalogued: " + ArrayUtils.toString(this.targets);
   }

   private void squashTasks(List<ResourceTask> tasks) {
      this.squasher.addTasks(tasks);
      tasks.clear();
      tasks.addAll(this.squasher.getSquashed());
   }

   static class TaskSquasher {
      private final Map<Class, TypeSquasher> _squashMap = new HashMap<>();
      private final List<ResourceTask> _unSquashableTasks = new ArrayList<>();

      public TaskSquasher() {
         this._squashMap.put(CraftInTableTask.class, new CraftSquasher());
         this._squashMap.put(UpgradeInSmithingTableTask.class, new SmithingSquasher());
      }

      public void addTask(ResourceTask t) {
         Class type = t.getClass();
         if (this._squashMap.containsKey(type)) {
            this._squashMap.get(type).add(t);
         } else {
            this._unSquashableTasks.add(t);
         }
      }

      public void addTasks(List<ResourceTask> tasks) {
         for (ResourceTask task : tasks) {
            this.addTask(task);
         }
      }

      public List<ResourceTask> getSquashed() {
         List<ResourceTask> result = new ArrayList<>();

         for (Class type : this._squashMap.keySet()) {
            result.addAll(this._squashMap.get(type).getSquashed());
         }

         result.addAll(this._unSquashableTasks);
         return result;
      }
   }
}
