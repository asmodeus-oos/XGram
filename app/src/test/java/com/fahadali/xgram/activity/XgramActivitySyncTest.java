package com.fahadali.xgram.activity;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class XgramActivitySyncTest {
  @Test
  public void isAllowedMetaColumn_acceptsOnlySchemaColumns () {
    assertTrue(XgramActivitySync.isAllowedMetaColumn("flood_until"));
    assertTrue(XgramActivitySync.isAllowedMetaColumn("flood_count"));
    assertTrue(XgramActivitySync.isAllowedMetaColumn("last_flood"));
    assertTrue(XgramActivitySync.isAllowedMetaColumn("day"));
    assertTrue(XgramActivitySync.isAllowedMetaColumn("requests_today"));
    assertTrue(XgramActivitySync.isAllowedMetaColumn("lookback_done"));

    assertFalse(XgramActivitySync.isAllowedMetaColumn(null));
    assertFalse(XgramActivitySync.isAllowedMetaColumn(""));
    assertFalse(XgramActivitySync.isAllowedMetaColumn("account"));
    assertFalse(XgramActivitySync.isAllowedMetaColumn("day; DROP TABLE meta;--"));
  }
}
