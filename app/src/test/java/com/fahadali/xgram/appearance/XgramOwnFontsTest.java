package com.fahadali.xgram.appearance;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class XgramOwnFontsTest {
  @Test
  public void extractZipFileName_handlesUnixWindowsAndNullPaths () {
    assertEquals("roboto-regular.ttf", XgramOwnFonts.extractZipFileName("fonts/Roboto-Regular.TTF"));
    assertEquals("roboto-bold.otf", XgramOwnFonts.extractZipFileName("fonts\\nested\\Roboto-Bold.OTF"));
    assertEquals("plain.ttc", XgramOwnFonts.extractZipFileName("Plain.TTC"));
    assertEquals("", XgramOwnFonts.extractZipFileName(null));
    assertEquals("", XgramOwnFonts.extractZipFileName(""));
    assertEquals("", XgramOwnFonts.extractZipFileName("folder/"));
  }
}
