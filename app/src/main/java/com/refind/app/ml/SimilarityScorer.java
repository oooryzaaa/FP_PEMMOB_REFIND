package com.refind.app.ml;

import com.refind.app.data.model.Report;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class SimilarityScorer {

    private static final Set<String> STOPWORDS = new HashSet<>(Arrays.asList(
            "yang", "dan", "di", "ke", "dari", "untuk", "dengan", "ini", "itu", "ada", "saya", "aku",
            "kamu", "barang", "hilang", "temuan", "ditemukan", "warna", "adalah", "atau", "pada",
            "dalam", "sebuah", "juga", "sudah", "belum", "the", "a", "an"));

    private static final Map<String, String> COLOR_MAP = new HashMap<>();

    static {
        COLOR_MAP.put("hitam", "#1A1A1A");
        COLOR_MAP.put("putih", "#F5F5F5");
        COLOR_MAP.put("abu", "#808080");
        COLOR_MAP.put("abu-abu", "#808080");
        COLOR_MAP.put("merah", "#D32F2F");
        COLOR_MAP.put("biru", "#1976D2");
        COLOR_MAP.put("hijau", "#388E3C");
        COLOR_MAP.put("kuning", "#FBC02D");
        COLOR_MAP.put("coklat", "#6D4C41");
        COLOR_MAP.put("cokelat", "#6D4C41");
        COLOR_MAP.put("orange", "#F57C00");
        COLOR_MAP.put("oranye", "#F57C00");
        COLOR_MAP.put("ungu", "#7B1FA2");
        COLOR_MAP.put("pink", "#EC407A");
        COLOR_MAP.put("emas", "#C9A227");
        COLOR_MAP.put("silver", "#B0BEC5");
        COLOR_MAP.put("transparan", "#E0E0E0");
    }

    private SimilarityScorer() {
    }

    public static double score(Report a, Report b) {
        Report lost = Report.TYPE_LOST.equals(a.getType()) ? a : b;
        Report found = Report.TYPE_FOUND.equals(a.getType()) ? b : a;

        double category = categorySimilarity(lost.getCategory(), found.getCategory());
        double color = colorSimilarity(resolveColor(lost), resolveColor(found));
        double labels = labelSimilarity(lost.getMlLabels(), found.getMlLabels());
        double text = textSimilarity(reportText(lost), reportText(found));
        double location = locationSimilarity(
                lost.getLatitude(), lost.getLongitude(),
                found.getLatitude(), found.getLongitude());

        return 0.30 * category + 0.20 * color + 0.25 * labels + 0.15 * text + 0.10 * location;
    }

    private static String reportText(Report report) {
        return (safe(report.getItemName()) + " " + safe(report.getDescription())).trim();
    }

    private static double categorySimilarity(String a, String b) {
        String first = safe(a).toLowerCase(Locale.ROOT).trim();
        String second = safe(b).toLowerCase(Locale.ROOT).trim();
        if (first.isEmpty() || second.isEmpty()) {
            return 0;
        }
        if (first.equals(second)) {
            return 1;
        }
        return first.contains(second) || second.contains(first) ? 0.5 : 0;
    }

    private static String resolveColor(Report report) {
        String hex = report.getDominantColorHex();
        if (hex != null && hex.matches("#[0-9a-fA-F]{6}")) {
            return hex;
        }
        String name = safe(report.getColor()).toLowerCase(Locale.ROOT).trim();
        return COLOR_MAP.get(name);
    }

    private static double colorSimilarity(String a, String b) {
        if (a == null || b == null) {
            return 0.5;
        }
        int[] first = parseHex(a);
        int[] second = parseHex(b);
        if (first == null || second == null) {
            return 0.5;
        }
        double distance = Math.sqrt(
                Math.pow(first[0] - second[0], 2)
                        + Math.pow(first[1] - second[1], 2)
                        + Math.pow(first[2] - second[2], 2));
        double normalized = distance / 441.6729;
        return Math.max(0, 1 - normalized);
    }

    private static int[] parseHex(String hex) {
        try {
            String clean = hex.replace("#", "");
            return new int[]{
                    Integer.parseInt(clean.substring(0, 2), 16),
                    Integer.parseInt(clean.substring(2, 4), 16),
                    Integer.parseInt(clean.substring(4, 6), 16)
            };
        } catch (Exception e) {
            return null;
        }
    }

    private static double labelSimilarity(java.util.List<String> first, java.util.List<String> second) {
        Set<String> a = toSet(first);
        Set<String> b = toSet(second);
        if (a.isEmpty() && b.isEmpty()) {
            return 0.5;
        }
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        Set<String> intersection = new HashSet<>(a);
        intersection.retainAll(b);
        Set<String> union = new HashSet<>(a);
        union.addAll(b);
        return union.isEmpty() ? 0 : (double) intersection.size() / union.size();
    }

    private static Set<String> toSet(java.util.List<String> values) {
        Set<String> result = new HashSet<>();
        if (values != null) {
            for (String value : values) {
                if (value != null) {
                    result.add(value.toLowerCase(Locale.ROOT));
                }
            }
        }
        return result;
    }

    private static double textSimilarity(String a, String b) {
        Set<String> first = tokenize(a);
        Set<String> second = tokenize(b);
        if (first.isEmpty() && second.isEmpty()) {
            return 0.5;
        }
        if (first.isEmpty() || second.isEmpty()) {
            return 0;
        }
        Set<String> intersection = new HashSet<>(first);
        intersection.retainAll(second);
        Set<String> union = new HashSet<>(first);
        union.addAll(second);
        return union.isEmpty() ? 0 : (double) intersection.size() / union.size();
    }

    private static Set<String> tokenize(String text) {
        Set<String> tokens = new HashSet<>();
        if (text == null) {
            return tokens;
        }
        String[] parts = text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+");
        for (String part : parts) {
            if (part.length() > 2 && !STOPWORDS.contains(part)) {
                tokens.add(part);
            }
        }
        return tokens;
    }

    private static double locationSimilarity(double lat1, double lng1, double lat2, double lng2) {
        if (lat1 == 0 || lng1 == 0 || lat2 == 0 || lng2 == 0) {
            return 0.5;
        }
        double km = haversineKm(lat1, lng1, lat2, lng2);
        if (km <= 1) {
            return 1;
        }
        if (km >= 5) {
            return 0;
        }
        return (5 - km) / 4;
    }

    public static double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        final double earthRadius = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return earthRadius * c;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
