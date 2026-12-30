package com.fahadali.xgram;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class XgramProxySubscriptionsTest {
  @Test
  public void isAllowedSubscriptionUrl_acceptsHttpAndHttpsOnly () {
    assertTrue(XgramProxySubscriptions.isAllowedSubscriptionUrl("https://example.com/sub.txt"));
    assertTrue(XgramProxySubscriptions.isAllowedSubscriptionUrl("http://example.com/sub.txt"));
    assertFalse(XgramProxySubscriptions.isAllowedSubscriptionUrl("file:///etc/passwd"));
    assertFalse(XgramProxySubscriptions.isAllowedSubscriptionUrl("javascript:alert(1)"));
    assertFalse(XgramProxySubscriptions.isAllowedSubscriptionUrl("https:///missing-host"));
    assertFalse(XgramProxySubscriptions.isAllowedSubscriptionUrl(null));
    assertFalse(XgramProxySubscriptions.isAllowedSubscriptionUrl(""));
  }

  @Test
  public void isAllowedRedirect_blocksHttpsDowngradeAndUnsafeSchemes () {
    assertTrue(XgramProxySubscriptions.isAllowedRedirect(
      "https://example.com/old",
      "https://cdn.example.com/new"
    ));
    assertTrue(XgramProxySubscriptions.isAllowedRedirect(
      "http://example.com/old",
      "https://example.com/new"
    ));
    assertFalse(XgramProxySubscriptions.isAllowedRedirect(
      "https://example.com/old",
      "http://example.com/downgraded"
    ));
    assertFalse(XgramProxySubscriptions.isAllowedRedirect(
      "https://example.com/old",
      "file:///data/local/tmp/x"
    ));
  }
}
