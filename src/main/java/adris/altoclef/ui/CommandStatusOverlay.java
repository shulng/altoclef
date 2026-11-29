package adris.altoclef.ui;

import adris.altoclef.AltoClef;
import adris.altoclef.multiversion.DrawContextWrapper;
import adris.altoclef.tasksystem.Task;
import org.joml.Matrix3x2fStack;
import java.awt.Color;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

public class CommandStatusOverlay {
   private final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss.SSS").withZone(ZoneId.from(ZoneOffset.of("+00:00")));
   private long runningSince;
   private long lastTime = 0L;
   private long pausedTime = -1L;
   private boolean paused = false;

   public void render(AltoClef mod, DrawContextWrapper context) {
      List<Task> tasks = Collections.emptyList();
      if (mod.getTaskRunner().getCurrentTaskChain() != null) {
         tasks = mod.getTaskRunner().getCurrentTaskChain().getTasks();
      }

      if (this.paused && !mod.isPaused()) {
         this.runningSince = Instant.now().minusMillis(this.pausedTime).toEpochMilli();
         this.lastTime = Instant.now().toEpochMilli();
         this.paused = false;
      }

      Matrix3x2fStack matrixStack = context.getMatrices();
      matrixStack.pushMatrix();
      this.drawTaskChain(context, Minecraft.getInstance().font, 10, 10, matrixStack, 10, tasks, mod);
      matrixStack.popMatrix();
   }

   private void drawTaskChain(DrawContextWrapper context, Font renderer, int x, int y, Matrix3x2fStack matrices, int maxLines, List<Task> tasks, AltoClef mod) {
      int whiteColor = -1;
      matrices.scale(0.5F, 0.5F);
      int fontHeight = 9;
      int addX = 4;
      int addY = fontHeight + 2;
      context.drawText(renderer, mod.getTaskRunner().statusReport, x, y, Color.LIGHT_GRAY.getRGB(), true);
      y += addY;
      if (tasks.isEmpty()) {
         if (mod.isPaused() && mod.getStoredTask() != null) {
            if (!this.paused) {
               this.paused = true;
               this.pausedTime = Instant.now().minusMillis(this.runningSince).toEpochMilli();
            }

            String realTime = this.DATE_TIME_FORMATTER.format(Instant.ofEpochMilli(this.pausedTime));
            context.drawText(renderer, "<" + realTime + ">", x, y, whiteColor, true);
            x += addX;
            y += addY;
            context.drawText(renderer, " (Paused)", x, y, Color.LIGHT_GRAY.getRGB(), true);
            this.renderTask(mod.getStoredTask(), context, renderer, x + addX * 2, y + addY);
         } else {
            if (mod.getTaskRunner().isActive()) {
               context.drawText(renderer, " (no task running) ", x, y, whiteColor, true);
            }

            if (this.lastTime + 10000L < Instant.now().toEpochMilli() && mod.getModSettings().shouldShowTimer()) {
               this.runningSince = Instant.now().toEpochMilli();
            }
         }
      } else {
         if (mod.getModSettings().shouldShowTimer()) {
            this.lastTime = Instant.now().toEpochMilli();
            String realTime = this.DATE_TIME_FORMATTER.format(Instant.now().minusMillis(this.runningSince));
            context.drawText(renderer, "<" + realTime + ">", x, y, whiteColor, true);
            x += addX;
            y += addY;
         }

         if (tasks.size() <= maxLines) {
            for (Task task : tasks) {
               this.renderTask(task, context, renderer, x, y);
               x += addX;
               y += addY;
            }
         } else {
            for (int i = 0; i < tasks.size(); i++) {
               if (i == 1) {
                  x += addX * 2;
                  context.drawText(renderer, "...", x, y, whiteColor, true);
               } else {
                  if (i != 0 && i <= tasks.size() - maxLines) {
                     continue;
                  }

                  this.renderTask(tasks.get(i), context, renderer, x, y);
               }

               x += addX;
               y += addY;
            }
         }
      }
   }

   private void renderTask(Task task, DrawContextWrapper context, Font renderer, int x, int y) {
      String taskName = task.getClass().getSimpleName() + " ";
      context.drawText(renderer, taskName, x, y, new Color(128, 128, 128).getRGB(), true);
      context.drawText(renderer, task.toString(), x + renderer.width(taskName), y, new Color(255, 255, 255).getRGB(), true);
   }

   public void resetTimer() {
      this.runningSince = Instant.now().toEpochMilli();
      this.lastTime = 0L;
      this.paused = false;
      this.pausedTime = -1L;
   }
}
