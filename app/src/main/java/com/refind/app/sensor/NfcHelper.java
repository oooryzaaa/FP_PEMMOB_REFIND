package com.refind.app.sensor;

import android.content.Context;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.tech.Ndef;
import android.nfc.tech.NdefFormatable;

import com.refind.app.util.Constants;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class NfcHelper {

    public static final String UID_PREFIX = "UID-";

    /** Reader-mode flags covering all standard NFC tag families (NTAG, MIFARE, ISO-DEP, FeliCa, ISO 15693). */
    public static final int READER_FLAGS =
            NfcAdapter.FLAG_READER_NFC_A
                    | NfcAdapter.FLAG_READER_NFC_B
                    | NfcAdapter.FLAG_READER_NFC_F
                    | NfcAdapter.FLAG_READER_NFC_V
                    | NfcAdapter.FLAG_READER_NFC_BARCODE;

    public interface WriteCallback {
        void onSuccess();

        void onError(String message);
    }

    public interface BindCallback {
        void onSuccess(String boundTagId, boolean writtenNdef);

        void onError(String message);
    }

    private NfcHelper() {
    }

    public static boolean isSupported(Context context) {
        return context.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_NFC);
    }

    public static boolean isEnabled(Context context) {
        NfcAdapter adapter = NfcAdapter.getDefaultAdapter(context);
        return adapter != null && adapter.isEnabled();
    }

    /**
     * Reads a ReFind item ID from an NDEF tag if present, or falls back to the tag's unique
     * hardware UID ({@code UID-<HEX>}) so read-only / non-NDEF tags (keychains, transit cards,
     * ID cards) are still reliably detected.
     */
    public static String readTagIdentifier(Tag tag) {
        if (tag == null) {
            return null;
        }
        String ndefItemId = readItemId(tag);
        if (ndefItemId != null && !ndefItemId.isEmpty()) {
            return ndefItemId;
        }
        return formatUid(tag.getId());
    }

    public static String readItemId(Tag tag) {
        if (tag == null) {
            return null;
        }
        Ndef ndef = Ndef.get(tag);
        if (ndef == null) {
            return null;
        }
        try {
            NdefMessage cached = ndef.getCachedNdefMessage();
            String parsedCached = parseMessage(cached);
            if (parsedCached != null && !parsedCached.isEmpty()) {
                return parsedCached;
            }
            ndef.connect();
            try {
                NdefMessage message = ndef.getNdefMessage();
                return parseMessage(message);
            } finally {
                safeClose(ndef);
            }
        } catch (Exception e) {
            return null;
        }
    }

    public static String formatUid(byte[] idBytes) {
        if (idBytes == null || idBytes.length == 0) {
            return null;
        }
        StringBuilder hex = new StringBuilder(UID_PREFIX.length() + idBytes.length * 2);
        hex.append(UID_PREFIX);
        for (byte b : idBytes) {
            hex.append(String.format(Locale.ROOT, "%02X", b & 0xFF));
        }
        return hex.toString();
    }

    private static String parseMessage(NdefMessage message) {
        if (message == null) {
            return null;
        }
        for (NdefRecord record : message.getRecords()) {
            byte[] payload = record.getPayload();
            if (payload == null || payload.length == 0) {
                continue;
            }
            String text = new String(payload, StandardCharsets.UTF_8);
            String extracted = extractItemIdFromPayload(text);
            if (extracted != null && !extracted.isEmpty()) {
                return extracted;
            }
        }
        return null;
    }

    /** Pure helper extracted for unit testing. */
    public static String extractItemIdFromPayload(String payload) {
        if (payload == null || payload.isEmpty()) {
            return null;
        }
        int uriIndex = payload.indexOf("/i/");
        if (uriIndex >= 0) {
            String cleaned = clean(payload.substring(uriIndex + 3));
            if (!cleaned.isEmpty()) {
                return cleaned;
            }
        }
        int schemeIndex = payload.indexOf("item/");
        if (schemeIndex >= 0) {
            String cleaned = clean(payload.substring(schemeIndex + 5));
            if (!cleaned.isEmpty()) {
                return cleaned;
            }
        }
        int prefixIndex = payload.indexOf("ReFind:");
        if (prefixIndex >= 0) {
            String cleaned = clean(payload.substring(prefixIndex + 7));
            if (!cleaned.isEmpty()) {
                return cleaned;
            }
        }
        return null;
    }

    private static String clean(String value) {
        String result = value.trim();
        int end = 0;
        while (end < result.length()) {
            char c = result.charAt(end);
            if (Character.isLetterOrDigit(c) || c == '-' || c == '_') {
                end++;
            } else {
                break;
            }
        }
        return result.substring(0, end);
    }

    /**
     * Attempts to write a ReFind NDEF message to {@code tag}; if the tag is read-only,
     * unformattable, or does not support NDEF, automatically binds using its unique hardware UID.
     */
    public static void writeOrBindTag(Tag tag, String itemId, BindCallback callback) {
        if (tag == null) {
            callback.onError("Tag NFC tidak terbaca");
            return;
        }
        NdefMessage message = buildMessage(itemId);
        int messageSize = message.toByteArray().length;

        Ndef ndef = Ndef.get(tag);
        if (ndef != null) {
            try {
                ndef.connect();
                try {
                    if (ndef.isWritable() && ndef.getMaxSize() >= messageSize) {
                        ndef.writeNdefMessage(message);
                        callback.onSuccess(itemId, true);
                        return;
                    }
                } finally {
                    safeClose(ndef);
                }
            } catch (Exception ignored) {
                // Fall through to hardware UID binding below.
            }
        } else {
            NdefFormatable formatable = NdefFormatable.get(tag);
            if (formatable != null) {
                try {
                    formatable.connect();
                    try {
                        formatable.format(message);
                        callback.onSuccess(itemId, true);
                        return;
                    } finally {
                        safeClose(formatable);
                    }
                } catch (Exception ignored) {
                    // Fall through to hardware UID binding below.
                }
            }
        }

        String uid = formatUid(tag.getId());
        if (uid != null && !uid.isEmpty()) {
            callback.onSuccess(uid, false);
        } else {
            callback.onError("Tag NFC tidak dapat ditulis atau dibaca ID-nya");
        }
    }

    public static void writeItemTag(Tag tag, String itemId, WriteCallback callback) {
        writeOrBindTag(tag, itemId, new BindCallback() {
            @Override
            public void onSuccess(String boundTagId, boolean writtenNdef) {
                callback.onSuccess();
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    public static NdefMessage buildMessage(String itemId) {
        NdefRecord uriRecord = NdefRecord.createUri(Constants.NFC_URI_PREFIX + itemId);
        NdefRecord textRecord = NdefRecord.createTextRecord("en", "ReFind:" + itemId);
        return new NdefMessage(new NdefRecord[]{uriRecord, textRecord});
    }

    private static void safeClose(android.nfc.tech.TagTechnology tech) {
        try {
            tech.close();
        } catch (Exception ignored) {
        }
    }
}
