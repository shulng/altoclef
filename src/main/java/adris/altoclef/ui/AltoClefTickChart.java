package adris.altoclef.ui;

import adris.altoclef.AltoClef;
import adris.altoclef.multiversion.DrawContextWrapper;
import adris.altoclef.multiversion.InGameHudVer;
import adris.altoclef.util.FastColor.ARGB32;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fStack;

public class AltoClefTickChart {
   protected final Font textRenderer;
   protected final List<Long> list = new ArrayList<>();

   public AltoClefTickChart(Font textRenderer) {
      this.textRenderer = textRenderer;
   }

   public void pushTickNanos(long nanoTime) {
      this.list.add(nanoTime);
   }

   public void render(AltoClef mod, DrawContextWrapper context, int x, int width) {
      if (!InGameHudVer.shouldShowDebugHud() && mod.getTaskRunner().isActive()) {
         int height = context.getScaledWindowHeight();
         context.fill(x, height - 37, x + width, height, -1873784752);
         long m = 2147483647L;
         long n = -2147483648L;

         while (this.list.size() >= width - 1) {
            this.list.remove(0);
         }

         for (int i = 0; i < this.list.size(); i++) {
            int p = x + i + 1;
            long r = this.get(i);
            m = Math.min(m, r);
            n = Math.max(n, r);
            this.drawTotalBar(context, p, height, i);
         }

         context.drawHorizontalLine(x, x + width - 1, height - 37, -2236963);
         context.drawHorizontalLine(x, x + width - 1, height - 1, -2236963);
         context.drawVerticalLine(x, height - 37, height, -2236963);
         context.drawVerticalLine(x + width - 1, height - 37, height, -2236963);
         this.drawBorderedText(context, "50 ms", x + 1, height - 37 + 1);
      }
   }

   protected void drawTotalBar(DrawContextWrapper context, int x, int y, int index) {
      long l = this.list.get(index);
      int i = this.getHeight(l);
      int j = this.getColor(l);
      context.fill(x, y - i, x + 1, y, j);
   }

   protected long get(int index) {
      return this.list.get(index);
   }

   protected void drawBorderedText(DrawContextWrapper context, String string, int x, int y) {
      Matrix3x2fStack matrixStack = context.getMatrices();
      matrixStack.pushMatrix();
      matrixStack.scale(0.5F, 0.5F);
      context.fill(x * 2, y * 2, x * 2 + this.textRenderer.width(string) + 2, y * 2 + 9 + 1, -1873784752);
      context.drawText(this.textRenderer, string, (x + 1) * 2, (y + 1) * 2, 15329769, false);
      matrixStack.popMatrix();
   }

   protected int getHeight(double value) {
      return (int)Math.round(nanosToMillis(value) * 37.0 / 50.0);
   }

   protected int getColor(long value) {
      float maxMs = 50.0F;
      double ms = nanosToMillis(value);
      return ms > maxMs ? -1 : this.getColor(ms / maxMs, -16711936, -14336, -65536);
   }

   protected int getColor(double value, int minColor, int medianColor, int maxColor) {
      return value < 0.5 ? lerp((float)(value / 0.5), minColor, medianColor) : lerp((float)((value - 0.5) / 0.5), medianColor, maxColor);
   }

   private static int lerp(float delta, int start, int end) {
      int i = (int)Mth.lerp(delta, ARGB32.getAlpha(start), ARGB32.getAlpha(end));
      int j = (int)Mth.lerp(delta, ARGB32.getRed(start), ARGB32.getRed(end));
      int k = (int)Mth.lerp(delta, ARGB32.getGreen(start), ARGB32.getGreen(end));
      int l = (int)Mth.lerp(delta, ARGB32.getBlue(start), ARGB32.getBlue(end));
      return ARGB32.getArgb(i, j, k, l);
   }

   private static double nanosToMillis(double nanos) {
      return nanos / 1000000.0;
   }
}
