package com.refind.app.util;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class DateUtils {

    private DateUtils() {
    }

    public static String format(long millis) {
        if (millis <= 0) {
            return "-";
        }
        SimpleDateFormat format = new SimpleDateFormat("dd MMM yyyy · HH:mm", new Locale("id", "ID"));
        return format.format(new Date(millis));
    }

    public static String formatDate(long millis) {
        if (millis <= 0) {
            return "-";
        }
        SimpleDateFormat format = new SimpleDateFormat("dd MMM yyyy", new Locale("id", "ID"));
        return format.format(new Date(millis));
    }

    public static String relative(long millis) {
        if (millis <= 0) {
            return "-";
        }
        long diff = System.currentTimeMillis() - millis;
        long minutes = diff / (60 * 1000L);
        if (minutes < 1) {
            return "Baru saja";
        }
        if (minutes < 60) {
            return minutes + " menit lalu";
        }
        long hours = minutes / 60;
        if (hours < 24) {
            return hours + " jam lalu";
        }
        long days = hours / 24;
        if (days < 30) {
            return days + " hari lalu";
        }
        return formatDate(millis);
    }
}
