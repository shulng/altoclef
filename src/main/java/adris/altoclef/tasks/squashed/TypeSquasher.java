package adris.altoclef.tasks.squashed;

import adris.altoclef.tasks.ResourceTask;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public abstract class TypeSquasher<T extends ResourceTask> {
   private final List<T> _tasks = new ArrayList<>();

   void add(T task) {
      this._tasks.add(task);
   }

   public List<ResourceTask> getSquashed() {
      return this._tasks.isEmpty() ? Collections.emptyList() : this.getSquashed(this._tasks);
   }

   protected abstract List<ResourceTask> getSquashed(List<T> var1);
}
