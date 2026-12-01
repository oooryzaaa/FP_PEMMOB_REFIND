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

public final class NfcHelper {

    public interface WriteCallback {
        void onSuccess();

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

    public static String readItemId(Tag tag) {
        if (tag == null) {
            return null;
        }
        Ndef ndef = Ndef.get(tag);
        if (ndef == null) {
            return null;
        }
        try {
            ndef.connect();
            NdefMessage message = ndef.getNdefMessage();
            ndef.close();
            return parseMessage(message);
        } catch (Exception e) {
            return null;
        }
    }

    private static String parseMessage(NdefMessage message) {
        if (message == null) {
            return null;
        }
        for (NdefRecord record : message.getRecords()) {
            String text = new String(record.getPayload(), StandardCharsets.UTF_8);
            int uriIndex = text.indexOf("/i/");
            if (uriIndex >= 0) {
                return clean(text.substring(uriIndex + 3));
            }
            int prefixIndex = text.indexOf("ReFind:");
            if (prefixIndex >= 0) {
                return clean(text.substring(prefixIndex + 7));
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

    public static void writeItemTag(Tag tag, String itemId, WriteCallback callback) {
        Ndef ndef = Ndef.get(tag);
        if (ndef != null) {
            try {
                ndef.connect();
                if (!ndef.isWritable()) {
                    ndef.close();
                    callback.onError("Tag NFC read-only");
                    return;
                }
                ndef.writeNdefMessage(buildMessage(itemId));
                ndef.close();
                callback.onSuccess();
            } catch (Exception e) {
                callback.onError(e.getMessage());
            }
            return;
        }
        NdefFormatable formatable = NdefFormatable.get(tag);
        if (formatable != null) {
            try {
                formatable.connect();
                formatable.format(buildMessage(itemId));
                formatable.close();
                callback.onSuccess();
            } catch (Exception e) {
                callback.onError(e.getMessage());
            }
            return;
        }
        callback.onError("Tag tidak mendukung NDEF");
    }

    public static NdefMessage buildMessage(String itemId) {
        NdefRecord uriRecord = NdefRecord.createUri(Constants.NFC_URI_PREFIX + itemId);
        NdefRecord textRecord = NdefRecord.createTextRecord("en", "ReFind:" + itemId);
        return new NdefMessage(new NdefRecord[]{uriRecord, textRecord});
    }
}
