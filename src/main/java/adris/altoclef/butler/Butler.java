package adris.altoclef.butler;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.eventbus.EventBus;
import adris.altoclef.eventbus.events.ChatMessageEvent;
import adris.altoclef.eventbus.events.TaskFinishedEvent;
import adris.altoclef.ui.MessagePriority;
import java.util.Objects;
import net.minecraft.network.chat.ChatType;

public class Butler {
   private static final String BUTLER_MESSAGE_START = "` ";
   private final AltoClef mod;
   private final WhisperChecker whisperChecker = new WhisperChecker();
   private final UserAuth userAuth;
   private String currentUser = null;
   private boolean commandInstantRan = false;
   private boolean commandFinished = false;

   public Butler(AltoClef mod) {
      this.mod = mod;
      this.userAuth = new UserAuth(mod);
      EventBus.subscribe(TaskFinishedEvent.class, evt -> {
         if (this.currentUser != null) {
            this.currentUser = null;
         }
      });
      EventBus.subscribe(ChatMessageEvent.class, evt -> {
         boolean debug = ButlerConfig.getInstance().whisperFormatDebug;
         String message = evt.messageContent();
         String sender = evt.senderName();
         ChatType messageType = evt.messageType();
         String receiver = mod.getPlayer().getName().getString();
         if (sender != null && !Objects.equals(sender, receiver) && shouldAccept(messageType)) {
            String wholeMessage = sender + " " + receiver + " " + message;
            if (debug) {
               Debug.logMessage("RECEIVED WHISPER: \"" + wholeMessage + "\".");
            }

            this.mod.getButler().receiveMessage(wholeMessage, receiver);
         }
      });
   }

   private static boolean shouldAccept(ChatType messageType) {
      return messageType.chat().style().isItalic()
         && messageType.chat().style().getColor() != null
         && Objects.equals(messageType.chat().style().getColor().serialize(), "gray");
   }

   private void receiveMessage(String msg, String receiver) {
      WhisperChecker.MessageResult result = this.whisperChecker.receiveMessage(this.mod, receiver, msg);
      if (result != null) {
         this.receiveWhisper(result.from, result.message);
      } else if (ButlerConfig.getInstance().whisperFormatDebug) {
         Debug.logMessage("    Not Parsing: MSG format not found.");
      }
   }

   private void receiveWhisper(String username, String message) {
      boolean debug = ButlerConfig.getInstance().whisperFormatDebug;
      if (message.startsWith("` ")) {
         if (debug) {
            Debug.logMessage("    Rejecting: MSG is detected to be sent from another bot.");
         }
      } else {
         if (this.userAuth.isUserAuthorized(username)) {
            this.executeWhisper(username, message);
         } else {
            if (debug) {
               Debug.logMessage("    Rejecting: User \"" + username + "\" is not authorized.");
            }

            if (ButlerConfig.getInstance().sendAuthorizationResponse) {
               this.sendWhisper(username, ButlerConfig.getInstance().failedAuthorizationResposne.replace("{from}", username), MessagePriority.UNAUTHORIZED);
            }
         }
      }
   }

   public boolean isUserAuthorized(String username) {
      return this.userAuth.isUserAuthorized(username);
   }

   public void onLog(String message, MessagePriority priority) {
      if (this.currentUser != null) {
         this.sendWhisper(message, priority);
      }
   }

   public void onLogWarning(String message, MessagePriority priority) {
      if (this.currentUser != null) {
         this.sendWhisper("[WARNING:] " + message, priority);
      }
   }

   public void tick() {
   }

   public String getCurrentUser() {
      return this.currentUser;
   }

   public boolean hasCurrentUser() {
      return this.currentUser != null;
   }

   private void executeWhisper(String username, String message) {
      String prevUser = this.currentUser;
      this.commandInstantRan = true;
      this.commandFinished = false;
      this.currentUser = username;
      this.sendWhisper("Command Executing: " + message, MessagePriority.TIMELY);
      String prefix = this.mod.getModSettings().getCommandPrefix();
      AltoClef.getCommandExecutor().execute(prefix + message, () -> {
         this.sendWhisper("Command Finished: " + message, MessagePriority.TIMELY);
         if (!this.commandInstantRan) {
            this.currentUser = null;
         }

         this.commandFinished = true;
      }, e -> {
         for (String msg : e.getMessage().split("\n")) {
            this.sendWhisper("TASK FAILED: " + msg, MessagePriority.ASAP);
         }

         e.printStackTrace();
         this.currentUser = null;
         this.commandInstantRan = false;
      });
      this.commandInstantRan = false;
      if (this.commandFinished) {
         this.currentUser = prevUser;
      }
   }

   private void sendWhisper(String message, MessagePriority priority) {
      if (this.currentUser != null) {
         this.sendWhisper(this.currentUser, message, priority);
      } else {
         Debug.logWarning("Failed to send butler message as there are no users present: " + message);
      }
   }

   private void sendWhisper(String username, String message, MessagePriority priority) {
      this.mod.getMessageSender().enqueueWhisper(username, "` " + message, priority);
   }
}
