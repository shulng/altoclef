package adris.altoclef.butler;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.util.time.TimerGame;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

public class WhisperChecker {
   private static final TimerGame _repeatTimer = new TimerGame(0.1);
   private static String _lastMessage = null;

   public static WhisperChecker.MessageResult tryParse(String ourUsername, String whisperFormat, String message) {
      List<String> parts = new ArrayList<>(List.of("{from}", "{to}", "{message}"));
      parts.sort(Comparator.comparingInt(whisperFormat::indexOf));
      parts.removeIf(partx -> !whisperFormat.contains(partx));
      ArrayList<String> messageParts = new ArrayList<>(Arrays.stream(message.split(" ")).toList());
      WhisperChecker.MessageResult result = new WhisperChecker.MessageResult();

      for (int i = 0; i < parts.size(); i++) {
         String part = parts.get(i);
         if (messageParts.isEmpty()) {
            return null;
         }

         if (part.equals("{from}")) {
            result.from = messageParts.remove(0);
         } else if (part.equals("{to}")) {
            String toUser = messageParts.remove(0);
            if (!toUser.equals(ourUsername)) {
               Debug.logInternal("Rejected message since it is sent to " + toUser + " and not " + ourUsername);
               return null;
            }
         } else {
            if (!part.equals("{message}")) {
               throw new IllegalArgumentException("Unknown part: " + part);
            }

            List<String> messageList = messageParts.subList(0, messageParts.size() - (parts.size() - i - 1));
            StringBuilder msg = new StringBuilder(messageList.get(0));

            for (int j = 1; j < messageList.size(); j++) {
               msg.append(" ").append(messageList.get(j));
            }

            result.message = msg.toString();
         }
      }

      return result;
   }

   public WhisperChecker.MessageResult receiveMessage(AltoClef mod, String ourUsername, String msg) {
      String foundMiddlePart = "";
      int index = -1;
      boolean duplicate = msg.equals(_lastMessage);
      if (duplicate && !_repeatTimer.elapsed()) {
         _repeatTimer.reset();
         return null;
      }

      _lastMessage = msg;

      for (String format : ButlerConfig.getInstance().whisperFormats) {
         WhisperChecker.MessageResult check = tryParse(ourUsername, format, msg);
         if (check != null) {
            String user = check.from;
            String message = check.message;
            if (user != null && message != null) {
               return check;
            }
            break;
         }
      }

      return null;
   }

   public static class MessageResult {
      public String from;
      public String message;

      @Override
      public String toString() {
         return "MessageResult{from='" + this.from + "', message='" + this.message + "'}";
      }
   }
}
