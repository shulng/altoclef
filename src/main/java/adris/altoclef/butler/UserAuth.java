package adris.altoclef.butler;

import adris.altoclef.AltoClef;
import adris.altoclef.util.helpers.ConfigHelper;

public class UserAuth {
   private static final String BLACKLIST_PATH = "altoclef_butler_blacklist.txt";
   private static final String WHITELIST_PATH = "altoclef_butler_whitelist.txt";
   private final AltoClef _mod;
   private UserListFile _blacklist;
   private UserListFile _whitelist;

   public UserAuth(AltoClef mod) {
      this._mod = mod;
      ConfigHelper.ensureCommentedListFileExists(
         "altoclef_butler_blacklist.txt",
         "Add butler blacklisted players here.\nMake sure useButlerBlacklist is set to true in the settings file.\nAnything after a pound sign (#) will be ignored."
      );
      ConfigHelper.ensureCommentedListFileExists(
         "altoclef_butler_whitelist.txt",
         "Add butler whitelisted players here.\nMake sure useButlerWhitelist is set to true in the settings file.\nAnything after a pound sign (#) will be ignored."
      );
      UserListFile.load("altoclef_butler_blacklist.txt", newList -> this._blacklist = newList);
      UserListFile.load("altoclef_butler_whitelist.txt", newList -> this._whitelist = newList);
   }

   public boolean isUserAuthorized(String username) {
      if (ButlerConfig.getInstance().useButlerBlacklist && this._blacklist.containsUser(username)) {
         return false;
      } else {
         return ButlerConfig.getInstance().useButlerWhitelist ? this._whitelist.containsUser(username) : true;
      }
   }
}
