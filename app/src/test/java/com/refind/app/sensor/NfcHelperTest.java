package com.refind.app.sensor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class NfcHelperTest {

    @Test
    public void formatUidReturnsUppercaseHexWithPrefix() {
        byte[] uid = new byte[]{0x04, (byte) 0xA1, (byte) 0xB2, 0x0F};
        assertEquals("UID-04A1B20F", NfcHelper.formatUid(uid));
    }

    @Test
    public void formatUidReturnsNullForNullOrEmpty() {
        assertNull(NfcHelper.formatUid(null));
        assertNull(NfcHelper.formatUid(new byte[0]));
    }

    @Test
    public void extractItemIdFromHttpsUri() {
        assertEquals("abc_123-XYZ",
                NfcHelper.extractItemIdFromPayload("https://refind.app/i/abc_123-XYZ"));
    }

    @Test
    public void extractItemIdFromCustomScheme() {
        assertEquals("item-42",
                NfcHelper.extractItemIdFromPayload("refind://item/item-42?src=nfc"));
    }

    @Test
    public void extractItemIdFromTextPrefix() {
        assertEquals("doc99",
                NfcHelper.extractItemIdFromPayload("\u0002enReFind:doc99 "));
    }

    @Test
    public void extractItemIdReturnsNullForUnrelatedPayload() {
        assertNull(NfcHelper.extractItemIdFromPayload("https://example.com/hello"));
        assertNull(NfcHelper.extractItemIdFromPayload(""));
        assertNull(NfcHelper.extractItemIdFromPayload(null));
    }
}
