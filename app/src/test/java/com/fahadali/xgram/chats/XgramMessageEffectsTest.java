package com.fahadali.xgram.chats;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class XgramMessageEffectsTest {
  @Before
  @After
  public void resetCache () {
    XgramMessageEffects.clearPlayedCacheForTest();
  }

  @Test
  public void playedCache_evictsOldestEntriesAndNeverExceedsCap () {
    int totalInserted = XgramMessageEffects.MAX_PLAYED_CACHE * 3;
    for (int i = 0; i < totalInserted; i++) {
      XgramMessageEffects.markPlayed("chat_" + i);
    }
    assertEquals(XgramMessageEffects.MAX_PLAYED_CACHE, XgramMessageEffects.playedCacheSize());
    assertFalse("Oldest entry should have been evicted", XgramMessageEffects.wasPlayed("chat_0"));
    assertTrue("Newest entry should remain cached", XgramMessageEffects.wasPlayed("chat_" + (totalInserted - 1)));
  }
}
