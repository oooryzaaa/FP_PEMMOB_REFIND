package com.refind.app.ml;

import com.refind.app.data.model.Report;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class SimilarityScorer {

    public static final class MatchAnalysis {
        private final double totalScore;
        private final double categoryScore;
        private final double colorScore;
        private final double labelScore;
        private final double textScore;
        private final double locationScore;
        private final double distanceKm;
        private final boolean hasPhotos;
        private final List<String> reasons;

        MatchAnalysis(double totalScore, double categoryScore, double colorScore,
                      double labelScore, double textScore, double locationScore,
                      double distanceKm, boolean hasPhotos, List<String> reasons) {
            this.totalScore = totalScore;
            this.categoryScore = categoryScore;
            this.colorScore = colorScore;
            this.labelScore = labelScore;
            this.textScore = textScore;
            this.locationScore = locationScore;
            this.distanceKm = distanceKm;
            this.hasPhotos = hasPhotos;
            this.reasons = Collections.unmodifiableList(new ArrayList<>(reasons));
        }

        public double getTotalScore() {
            return totalScore;
        }

        public int getScorePercent() {
            return Math.max(0, Math.min(100, (int) Math.round(totalScore * 100.0)));
        }

        public double getCategoryScore() {
            return categoryScore;
        }

        public double getColorScore() {
            return colorScore;
        }

        public double getLabelScore() {
            return labelScore;
        }

        public double getTextScore() {
            return textScore;
        }

        public double getLocationScore() {
            return locationScore;
        }

        public double getDistanceKm() {
            return distanceKm;
        }

        public boolean hasPhotos() {
            return hasPhotos;
        }

        public List<String> getReasons() {
            return reasons;
        }
    }

    private static final Set<String> STOPWORDS = new HashSet<>(Arrays.asList(
            // General Indonesian & English stopwords
            "yang", "dan", "di", "ke", "dari", "untuk", "dengan", "ini", "itu", "ada", "saya", "aku",
            "kamu", "barang", "hilang", "temuan", "ditemukan", "warna", "adalah", "atau", "pada",
            "dalam", "sebuah", "juga", "sudah", "belum", "the", "a", "an", "merk", "merek", "tipe",
            "jenis", "bekas", "baru",
            // Color names (evaluated separately via colorSimilarity, excluded from text tokens)
            "hitam", "putih", "abu", "abu-abu", "merah", "biru", "hijau", "kuning", "coklat", "cokelat",
            "orange", "oranye", "ungu", "pink", "emas", "silver", "transparan",
            "black", "white", "red", "blue", "green", "yellow", "brown", "purple", "gold", "clear"));

    private static final Set<String> GENERIC_LABELS = new HashSet<>(Arrays.asList(
            "product", "material", "plastic", "metal", "gadget", "electronics",
            "electronic device", "technology", "hand", "finger", "gesture", "thumb",
            "table", "tabletop", "wood", "font", "rectangle", "dark", "black", "white",
            "gray", "grey", "color", "colour", "component", "everyday carry", "design",
            "brand", "logo", "label", "indoor", "pattern", "circle", "symbol", "image",
            "photography", "display device", "shadow", "output device", "multimedia",
            "communication device", "input device", "office supplies", "accessory", "steel",
            "silver", "aluminum", "textile", "object", "thing"));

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

    /** Minimum shared-word ratio (name + description) that counts as item evidence. */
    static final double MIN_TEXT_EVIDENCE = 0.15;
    /** Minimum shared ML label ratio that counts as item evidence. */
    static final double MIN_LABEL_EVIDENCE = 0.2;
    /** Highest score a pair without any item evidence can get (below the match threshold). */
    static final double NO_EVIDENCE_CAP = 0.45;

    private SimilarityScorer() {
    }

    private static boolean isGenericCategory(String category) {
        String value = safe(category).toLowerCase(Locale.ROOT).trim();
        return value.equals("lainnya") || value.equals("other");
    }

    public static double score(Report a, Report b) {
        return analyze(a, b).getTotalScore();
    }

    public static MatchAnalysis analyze(Report a, Report b) {
        if (a == null || b == null) {
            return new MatchAnalysis(0, 0, 0, 0, 0, 0, -1, false, Collections.emptyList());
        }
        Report lost = Report.TYPE_LOST.equals(a.getType()) ? a : b;
        Report found = (lost == a) ? b : a;

        double category = categorySimilarity(lost.getCategory(), found.getCategory());
        String lostColor = resolveColor(lost);
        String foundColor = resolveColor(found);
        double color = colorSimilarity(lostColor, foundColor);
        double labels = labelSimilarity(lost.getMlLabels(), found.getMlLabels());
        double text = textSimilarity(reportText(lost), reportText(found));
        double distanceKm = computeDistanceKm(
                lost.getLatitude(), lost.getLongitude(),
                found.getLatitude(), found.getLongitude());
        double location = locationSimilarityFromDistance(distanceKm);

        // "Lainnya" is a catch-all: sharing it says little about being the same item.
        if (category >= 0.99 && isGenericCategory(lost.getCategory())) {
            category = 0.5;
        }

        // Rebalanced weights: Specific Labels 30%, Text 25%, Category 20%, Color 15%, Location 10%.
        // Generic attributes (Category 20% + Color 15% + Location 10% = 45% max) can never pass 55% alone.
        double total = 0.30 * labels + 0.25 * text + 0.20 * category + 0.15 * color + 0.10 * location;

        Set<String> lostNameTokens = tokenize(lost.getItemName());
        Set<String> foundNameTokens = tokenize(found.getItemName());
        boolean hasBothNames = !lostNameTokens.isEmpty() && !foundNameTokens.isEmpty();
        Set<String> sharedNameTokens = new HashSet<>(lostNameTokens);
        sharedNameTokens.retainAll(foundNameTokens);
        boolean nameMismatch = hasBothNames && sharedNameTokens.isEmpty();

        boolean textEvidence = !tokenize(reportText(lost)).isEmpty()
                && !tokenize(reportText(found)).isEmpty() && text >= MIN_TEXT_EVIDENCE;
        boolean labelEvidence = !toSpecificLabels(lost.getMlLabels()).isEmpty()
                && !toSpecificLabels(found.getMlLabels()).isEmpty() && labels >= MIN_LABEL_EVIDENCE;

        // If item names disagree completely (e.g. "jam" vs "remot kipas"), cap score below threshold unless specific photo labels agree strongly.
        if (nameMismatch && (!labelEvidence || labels < 0.40)) {
            total = Math.min(total, NO_EVIDENCE_CAP);
        } else if (!textEvidence && !labelEvidence) {
            total = Math.min(total, NO_EVIDENCE_CAP);
        }

        boolean hasLostVisual = hasVisualData(lost);
        boolean hasFoundVisual = hasVisualData(found);
        boolean hasBothPhotos = hasLostVisual && hasFoundVisual;

        List<String> reasons = new ArrayList<>();
        if (category >= 0.99) {
            reasons.add("Kategori sama");
        } else if (category >= 0.5) {
            reasons.add("Kategori mirip");
        }
        if (lostColor != null && foundColor != null) {
            if (color >= 0.75) {
                reasons.add("Warna sama");
            } else if (color >= 0.60) {
                reasons.add("Warna mirip");
            }
        }
        if (!toSpecificLabels(lost.getMlLabels()).isEmpty()
                && !toSpecificLabels(found.getMlLabels()).isEmpty() && labels >= 0.35) {
            reasons.add("Objek foto cocok");
        }
        if (!tokenize(reportText(lost)).isEmpty() && !tokenize(reportText(found)).isEmpty() && text >= 0.25) {
            reasons.add("Deskripsi cocok");
        }
        if (distanceKm >= 0 && distanceKm <= 5.0) {
            reasons.add("Lokasi berdekatan (" + formatDistance(distanceKm) + ")");
        }
        if (reasons.isEmpty() && total > 0) {
            reasons.add("Kemiripan umum");
        }

        return new MatchAnalysis(total, category, color, labels, text, location,
                distanceKm, hasBothPhotos, reasons);
    }

    public static String formatDistance(double km) {
        if (km < 0) {
            return "";
        }
        if (km < 1.0) {
            int meters = Math.max(10, (int) (Math.round((km * 1000.0) / 10.0) * 10));
            return meters + " m";
        }
        return String.format(new Locale("id", "ID"), "%.1f km", km);
    }

    private static boolean hasVisualData(Report report) {
        boolean hasUrl = report.getPhotoUrl() != null && !report.getPhotoUrl().trim().isEmpty();
        boolean hasLabels = report.getMlLabels() != null && !report.getMlLabels().isEmpty();
        return hasUrl || hasLabels;
    }

    private static double computeDistanceKm(double lat1, double lng1, double lat2, double lng2) {
        if (lat1 == 0 || lng1 == 0 || lat2 == 0 || lng2 == 0) {
            return -1;
        }
        return haversineKm(lat1, lng1, lat2, lng2);
    }

    private static double locationSimilarityFromDistance(double km) {
        if (km < 0) {
            return 0.5;
        }
        if (km <= 1) {
            return 1;
        }
        if (km >= 5) {
            return 0;
        }
        return (5 - km) / 4;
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

    private static double labelSimilarity(List<String> first, List<String> second) {
        Set<String> a = toSpecificLabels(first);
        Set<String> b = toSpecificLabels(second);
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

    private static Set<String> toSpecificLabels(List<String> values) {
        Set<String> result = new HashSet<>();
        if (values != null) {
            for (String value : values) {
                if (value != null) {
                    String clean = value.toLowerCase(Locale.ROOT).trim();
                    if (!clean.isEmpty() && !GENERIC_LABELS.contains(clean)) {
                        result.add(clean);
                    }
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
