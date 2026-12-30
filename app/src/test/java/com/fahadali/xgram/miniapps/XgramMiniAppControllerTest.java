package com.fahadali.xgram.miniapps;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class XgramMiniAppControllerTest {
  @Test
  public void isSameOrigin_matchesIdenticalAndDefaultPortOrigins () {
    assertTrue(XgramMiniAppController.isSameOrigin(
      "https://app.example.com/start?x=1",
      "https://app.example.com/checkout#step2"
    ));
    assertTrue(XgramMiniAppController.isSameOrigin(
      "https://APP.EXAMPLE.COM:443/a",
      "https://app.example.com/b"
    ));
    assertTrue(XgramMiniAppController.isSameOrigin(
      "http://localhost:80/a",
      "http://localhost/b"
    ));
  }

  @Test
  public void isSameOrigin_rejectsCrossOriginAndInvalidUrls () {
    assertFalse(XgramMiniAppController.isSameOrigin(
      "https://app.example.com/start",
      "https://evil.example.com/start"
    ));
    assertFalse(XgramMiniAppController.isSameOrigin(
      "https://app.example.com/start",
      "http://app.example.com/start"
    ));
    assertFalse(XgramMiniAppController.isSameOrigin(
      "https://app.example.com:8443/start",
      "https://app.example.com/start"
    ));
    assertFalse(XgramMiniAppController.isSameOrigin(
      "https://app.example.com/start",
      "javascript:alert(1)"
    ));
    assertFalse(XgramMiniAppController.isSameOrigin(null, "https://app.example.com"));
    assertFalse(XgramMiniAppController.isSameOrigin("https://app.example.com", null));
    assertFalse(XgramMiniAppController.isSameOrigin("https://app.example.com", "not a valid uri :::"));
  }

  @Test
  public void isBlockedScheme_blocksLocalAndScriptSchemes () {
    assertTrue(XgramMiniAppController.isBlockedScheme("file"));
    assertTrue(XgramMiniAppController.isBlockedScheme("FILE"));
    assertTrue(XgramMiniAppController.isBlockedScheme("content"));
    assertTrue(XgramMiniAppController.isBlockedScheme("javascript"));
    assertTrue(XgramMiniAppController.isBlockedScheme("data"));
    assertTrue(XgramMiniAppController.isBlockedScheme("blob"));
    assertTrue(XgramMiniAppController.isBlockedScheme("about"));
    assertTrue(XgramMiniAppController.isBlockedScheme("vbscript"));
    assertTrue(XgramMiniAppController.isBlockedScheme(null));
    assertTrue(XgramMiniAppController.isBlockedScheme(""));

    assertFalse(XgramMiniAppController.isBlockedScheme("https"));
    assertFalse(XgramMiniAppController.isBlockedScheme("http"));
    assertFalse(XgramMiniAppController.isBlockedScheme("tg"));
    assertFalse(XgramMiniAppController.isBlockedScheme("mailto"));
  }
}
