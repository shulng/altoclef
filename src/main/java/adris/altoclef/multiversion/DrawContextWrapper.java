package adris.altoclef.multiversion;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fStack;

public class DrawContextWrapper {
   private final GuiGraphicsExtractor context;

   public static DrawContextWrapper of(GuiGraphicsExtractor context) {
      return context == null ? null : new DrawContextWrapper(context);
   }

   private DrawContextWrapper(GuiGraphicsExtractor context) {
      this.context = context;
   }

   public void fill(int x1, int y1, int x2, int y2, int color) {
      this.context.fill(x1, y1, x2, y2, color);
   }

   public void drawHorizontalLine(int x1, int x2, int y, int color) {
      this.context.horizontalLine(x1, x2, y, color);
   }

   public void drawVerticalLine(int x, int y1, int y2, int color) {
      this.context.verticalLine(x, y1, y2, color);
   }

   public void drawText(Font textRenderer, @Nullable String text, int x, int y, int color, boolean shadow) {
      this.context.text(textRenderer, text, x, y, color, shadow);
   }

   public Matrix3x2fStack getMatrices() {
      return this.context.pose();
   }

   public int getScaledWindowWidth() {
      return this.context.guiWidth();
   }

   public int getScaledWindowHeight() {
      return this.context.guiHeight();
   }
}
