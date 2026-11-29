package adris.altoclef;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class Debug {
   private static final int DEBUG_LOG_LEVEL = 0;
   private static final int WARN_LOG_LEVEL = 1;
   private static final int ERROR_LOG_LEVEL = 2;

   public static void logInternal(String message) {
      if (canLog(0)) {
         System.out.println("ALTO CLEF: " + message);
      }
   }

   public static void logInternal(String format, Object... args) {
      logInternal(String.format(format, args));
   }

   private static String getLogPrefix() {
      AltoClef altoClef = AltoClef.getInstance();
      return altoClef != null ? altoClef.getModSettings().getChatLogPrefix() : "[Alto Clef] ";
   }

   public static void logMessage(String message, boolean prefix) {
      if (Minecraft.getInstance() != null && Minecraft.getInstance().player != null) {
         if (prefix) {
            message = "§2§l§o" + getLogPrefix() + "§r" + message;
         }

         Minecraft.getInstance().gui.chatListener().handleSystemMessage(Component.literal(message), false);
      } else {
         logInternal(message);
      }
   }

   public static void logMessage(String message) {
      logMessage(message, true);
   }

   public static void logMessage(String format, Object... args) {
      logMessage(String.format(format, args));
   }

   public static void logWarning(String message) {
      if (canLog(1)) {
         System.out.println("ALTO CLEF: WARNING: " + message);
      }

      AltoClef altoClef = AltoClef.getInstance();
      if (altoClef != null
         && !altoClef.getModSettings().shouldHideAllWarningLogs()
         && Minecraft.getInstance() != null
         && Minecraft.getInstance().player != null) {
         String msg = "§2§l§o" + getLogPrefix() + "§c" + message + "§r";
         Minecraft.getInstance().gui.chatListener().handleSystemMessage(Component.literal(msg), false);
      }
   }

   public static void logWarning(String format, Object... args) {
      logWarning(String.format(format, args));
   }

   public static void logError(String message) {
      String stacktrace = getStack(2);
      if (canLog(2)) {
         System.err.println(message);
         System.err.println("at:");
         System.err.println(stacktrace);
      }

      if (Minecraft.getInstance() != null && Minecraft.getInstance().player != null) {
         String msg = "§2§l§c" + getLogPrefix() + "[ERROR] " + message + "\nat:\n" + stacktrace + "§r";
         Minecraft.getInstance().gui.chatListener().handleSystemMessage(Component.literal(msg), false);
      }
   }

   public static void logError(String format, Object... args) {
      logError(String.format(format, args));
   }

   public static void logStack() {
      logInternal("STACKTRACE: \n" + getStack(2));
   }

   private static String getStack(int toSkip) {
      StringBuilder stacktrace = new StringBuilder();

      for (StackTraceElement ste : Thread.currentThread().getStackTrace()) {
         if (toSkip-- <= 0) {
            stacktrace.append(ste.toString()).append("\n");
         }
      }

      return stacktrace.toString();
   }

   private static boolean canLog(int level) {
      if (AltoClef.getInstance() != null && AltoClef.getInstance().getModSettings() != null) {
         String enabledLogLevel = AltoClef.getInstance().getModSettings().getLogLevel();

         return switch (enabledLogLevel) {
            case "NONE" -> false;
            case "ALL" -> true;
            case "NORMAL" -> level == 1 || level == 2;
            case "WARN" -> level == 1;
            case "ERROR" -> level == 2;
            default -> level != 0;
         };
      } else {
         return true;
      }
   }
}
