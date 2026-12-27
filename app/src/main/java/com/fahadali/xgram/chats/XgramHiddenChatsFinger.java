/*
 * This file is a part of XGram, a fork of Telegram X
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.fahadali.xgram.chats;

import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.biometric.BiometricPrompt;

import org.thunderdog.challegram.BaseActivity;
import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.BiometricAuthentication;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.unsorted.Settings;

import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

/**
 * Hidden chats with the fingerprint instead of their password ({@link XgramHiddenChats}): off at first, turned on with the
 * password, per account, on this phone only. The password goes on working.
 * <p>
 * Somebody who knows the phone's PIN could add a finger of their own. A key in Android's key store that ends as soon as a
 * fingerprint is added tells: then the password is asked for, and the switch is off until it is turned on again with it.
 */
final class XgramHiddenChatsFinger {
  private XgramHiddenChatsFinger () { }

  interface Result {
    void onResult (boolean unlocked);
  }

  private static final String KEY_STORE = "AndroidKeyStore", CIPHER = "AES/GCM/NoPadding";

  private static String settingOf (int accountId) {
    return XgramHiddenChats.PIN_PREFIX + accountId + "_finger";
  }

  private static String keyOf (int accountId) {
    return "xgram_hidden_chats_" + accountId;
  }

  /** The phone has a fingerprint reader (or another strong one) and somebody's finger in it. */
  static boolean isAvailable () {
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && BiometricAuthentication.isStrongAvailable(true);
  }

  static boolean isOn (int accountId) {
    return Settings.instance().pmc().getBoolean(settingOf(accountId), false);
  }

  /** The caller has asked for the password. False: this phone can't. */
  static boolean turnOn (int accountId) {
    if (!isAvailable() || !makeKey(accountId)) {
      return false;
    }
    Settings.instance().pmc().putBoolean(settingOf(accountId), true);
    return true;
  }

  static void turnOff (int accountId) {
    Settings.instance().pmc().remove(settingOf(accountId));
    try {
      final KeyStore store = KeyStore.getInstance(KEY_STORE);
      store.load(null);
      store.deleteEntry(keyOf(accountId));
    } catch (Throwable t) {
      Log.i("XGram: no key of hidden chats to delete", t);
    }
  }

  /** Asks for the finger; false when it was not given, or can't be asked for (any more): the password is next. */
  static void ask (@NonNull BaseActivity context, int accountId, @NonNull Result result) {
    if (!isOn(accountId) || !isAvailable()) {
      result.onResult(false);
      return;
    }
    if (!isKeyValid(accountId)) {
      turnOff(accountId);
      UI.showToast(R.string.XgramHiddenChatsFingerChanged, android.widget.Toast.LENGTH_LONG);
      result.onResult(false);
      return;
    }
    final boolean[] answered = new boolean[1];
    BiometricAuthentication.authenticate(context, Lang.getString(R.string.XgramHiddenChats), Lang.getString(R.string.XgramHiddenChatsUsePassword), true, new BiometricAuthentication.Callback() {
      @Override
      public void onAuthenticated (BiometricPrompt.AuthenticationResult authentication, boolean strong) {
        answer(true);
      }

      @Override
      public void onAuthenticationError (CharSequence message, boolean isFatal) {
        if (isFatal) { // not a finger that wasn't recognized: the prompt goes on asking then
          answer(false);
        }
      }

      private void answer (boolean unlocked) {
        if (!answered[0]) {
          answered[0] = true;
          UI.post(() -> result.onResult(unlocked));
        }
      }
    });
  }

  private static boolean makeKey (int accountId) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
      return false;
    }
    try {
      final KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEY_STORE);
      generator.init(spec(accountId));
      generator.generateKey();
      return isKeyValid(accountId);
    } catch (Throwable t) {
      Log.w("XGram: can't make a key for hidden chats", t);
      return false;
    }
  }

  @RequiresApi(Build.VERSION_CODES.N)
  private static KeyGenParameterSpec spec (int accountId) {
    return new KeyGenParameterSpec.Builder(keyOf(accountId), KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setUserAuthenticationRequired(true)
      .setInvalidatedByBiometricEnrollment(true)
      .build();
  }

  /** No fingerprint was added (and the screen lock not taken off) since it was made. */
  private static boolean isKeyValid (int accountId) {
    try {
      final KeyStore store = KeyStore.getInstance(KEY_STORE);
      store.load(null);
      final SecretKey key = (SecretKey) store.getKey(keyOf(accountId), null);
      if (key == null) {
        return false;
      }
      Cipher.getInstance(CIPHER).init(Cipher.ENCRYPT_MODE, key); // KeyPermanentlyInvalidatedException when it ended
      return true;
    } catch (Throwable t) {
      Log.i("XGram: the key of hidden chats has ended", t);
      return false;
    }
  }
}
