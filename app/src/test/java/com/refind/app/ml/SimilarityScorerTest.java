package com.refind.app.ml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.refind.app.data.model.Report;
import com.refind.app.util.Constants;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class SimilarityScorerTest {

    private static Report buildReport(String type, String name, String category, String color,
                                      String hex, String description, double lat, double lng,
                                      String... mlLabels) {
        Report r = new Report();
        r.setType(type);
        r.setItemName(name);
        r.setCategory(category);
        r.setColor(color);
        r.setDominantColorHex(hex);
        r.setDescription(description);
        r.setLatitude(lat);
        r.setLongitude(lng);
        r.setMlLabels(Arrays.asList(mlLabels));
        return r;
    }

    @Test
    public void matchingLostAndFoundScoresAboveThresholdWithReasons() {
        Report lost = buildReport(
                Report.TYPE_LOST, "Dompet kulit hitam", "Dompet", "Hitam", "#1A1A1A",
                "Ada stiker kucing dan KTM di dalam", -7.2819, 112.7951,
                "wallet", "leather", "bag");
        Report found = buildReport(
                Report.TYPE_FOUND, "Dompet hitam ditemukan", "Dompet", "Hitam", "#1E1E1E",
                "Dompet kulit isi KTM dan stiker kucing", -7.2825, 112.7956,
                "wallet", "leather", "accessory");

        SimilarityScorer.MatchAnalysis analysis = SimilarityScorer.analyze(lost, found);

        assertTrue("Expected high score >= threshold, got " + analysis.getTotalScore(),
                analysis.getTotalScore() >= Constants.MATCH_THRESHOLD);
        assertTrue(analysis.getScorePercent() >= 80);
        assertTrue(analysis.hasPhotos());
        assertTrue(analysis.getReasons().contains("Kategori sama"));
        assertTrue(analysis.getReasons().contains("Warna sama"));
        assertTrue(analysis.getReasons().contains("Objek foto cocok"));
        assertTrue(analysis.getReasons().contains("Deskripsi cocok"));
        assertTrue(analysis.getReasons().stream().anyMatch(r -> r.startsWith("Lokasi berdekatan (")));
    }

    @Test
    public void unrelatedItemsScoreBelowThreshold() {
        Report lost = buildReport(
                Report.TYPE_LOST, "Dompet hitam", "Dompet", "Hitam", "#1A1A1A",
                "Isi KTP dan kartu debit", -7.2819, 112.7951,
                "wallet", "leather");
        Report found = buildReport(
                Report.TYPE_FOUND, "Botol minum biru", "Botol", "Biru", "#1976D2",
                "Tumbler stainless tutup putih", -7.3500, 112.7200,
                "bottle", "drinkware");

        double score = SimilarityScorer.score(lost, found);
        assertTrue("Expected low score < threshold, got " + score, score < Constants.MATCH_THRESHOLD);
    }

    /** Seen on device: same "Lainnya" category, same color and place, nothing else alike. */
    @Test
    public void differentItemsWithOnlyCategoryColorAndPlaceInCommonDoNotMatch() {
        Report lost = buildReport(
                Report.TYPE_LOST, "Payung lipat hitam", "Lainnya", "Hitam", null,
                "Payung lipat hitam gagang kayu", -7.2819, 112.7951);
        lost.setMlLabels(Collections.emptyList());
        Report found = buildReport(
                Report.TYPE_FOUND, "Jodoh yang hilang", "Lainnya", "Hitam", "#1A1A1A",
                "Cantik", -7.2819, 112.7951,
                "person", "hair");

        double score = SimilarityScorer.score(lost, found);
        assertTrue("Expected no match without item evidence, got " + score,
                score < Constants.MATCH_THRESHOLD);
    }

    @Test
    public void sameItemWithoutPhotosStillMatchesOnText() {
        Report lost = buildReport(
                Report.TYPE_LOST, "Payung lipat hitam", "Lainnya", "Hitam", null,
                "Payung lipat hitam gagang kayu", -7.2819, 112.7951);
        lost.setMlLabels(Collections.emptyList());
        Report found = buildReport(
                Report.TYPE_FOUND, "Payung hitam lipat", "Lainnya", "Hitam", null,
                "Payung lipat hitam gagang kayu", -7.2819, 112.7951);
        found.setMlLabels(Collections.emptyList());

        double score = SimilarityScorer.score(lost, found);
        assertTrue("Expected a match on text, got " + score, score >= Constants.MATCH_THRESHOLD);
    }

    @Test
    public void scoreWithoutFinderPhotoIsLowerThanWithMatchingPhoto() {
        Report lost = buildReport(
                Report.TYPE_LOST, "Dompet hitam", "Dompet", "Hitam", "#1A1A1A",
                "Stiker kucing di dalam", -7.2819, 112.7951,
                "wallet", "leather");
        Report foundWithPhoto = buildReport(
                Report.TYPE_FOUND, "Dompet hitam", "Dompet", "Hitam", "#1A1A1A",
                "Stiker kucing di dalam", -7.2820, 112.7952,
                "wallet", "leather");
        Report foundNoPhoto = buildReport(
                Report.TYPE_FOUND, "Dompet hitam", "Dompet", "Hitam", null,
                "Stiker kucing di dalam", -7.2820, 112.7952);
        foundNoPhoto.setMlLabels(Collections.emptyList());

        SimilarityScorer.MatchAnalysis withPhoto = SimilarityScorer.analyze(lost, foundWithPhoto);
        SimilarityScorer.MatchAnalysis noPhoto = SimilarityScorer.analyze(lost, foundNoPhoto);

        assertTrue(withPhoto.getTotalScore() > noPhoto.getTotalScore());
        assertFalse(noPhoto.hasPhotos());
        assertFalse(noPhoto.getReasons().contains("Objek foto cocok"));
    }

    @Test
    public void scoreIsSymmetricRegardlessOfArgumentOrder() {
        Report lost = buildReport(
                Report.TYPE_LOST, "Kunci motor Honda", "Kunci", "Silver", null,
                "Gantungan biru", -7.2819, 112.7951, "key");
        Report found = buildReport(
                Report.TYPE_FOUND, "Kunci motor", "Kunci", "Silver", null,
                "Ada gantungan biru", -7.2830, 112.7960, "key", "metal");

        assertEquals(SimilarityScorer.score(lost, found), SimilarityScorer.score(found, lost), 1e-9);
    }

    @Test
    public void colorNameAliasesMatchWithoutHex() {
        Report a = buildReport(Report.TYPE_LOST, "Tas", "Tas", "Coklat", null,
                "", -7.2819, 112.7951);
        Report b = buildReport(Report.TYPE_FOUND, "Tas", "Tas", "Cokelat", null,
                "", -7.2819, 112.7951);

        SimilarityScorer.MatchAnalysis analysis = SimilarityScorer.analyze(a, b);
        assertEquals(1.0, analysis.getColorScore(), 1e-6);
        assertTrue(analysis.getReasons().contains("Warna sama"));
    }

    @Test
    public void formatDistanceHandlesMetersAndKilometers() {
        assertEquals("120 m", SimilarityScorer.formatDistance(0.12));
        assertEquals("10 m", SimilarityScorer.formatDistance(0.002));
        assertEquals("1,5 km", SimilarityScorer.formatDistance(1.5));
        assertEquals("", SimilarityScorer.formatDistance(-1));
    }

    @Test
    public void nullOrEmptyFieldsDoNotThrow() {
        Report emptyA = new Report();
        Report emptyB = new Report();
        SimilarityScorer.MatchAnalysis analysis = SimilarityScorer.analyze(emptyA, emptyB);
        assertTrue(analysis.getTotalScore() >= 0 && analysis.getTotalScore() <= 1);
        assertEquals(0.0, SimilarityScorer.score(null, emptyA), 1e-9);
    }

    @Test
    public void watchAndRemoteWithSameColorAndCategoryDoNotMatch() {
        Report jamHitam = buildReport(
                Report.TYPE_LOST, "Jam", "Elektronik", "Hitam", "#1A1A1A",
                "Jam tangan merk alexandre christie warna hitam", -7.2819, 112.7951,
                "Product", "Material", "Plastic", "Dark", "Black", "Watch");
        Report remotHitam = buildReport(
                Report.TYPE_FOUND, "Remot Kipas", "Elektronik", "Hitam", "#1A1A1A",
                "Kecil dengan 6 tombol dan bermerk krisbow", -7.2819, 112.7951,
                "Product", "Material", "Plastic", "Dark", "Black", "Electronics", "Remote control");

        double score = SimilarityScorer.score(jamHitam, remotHitam);
        assertTrue("Expected score below threshold 0.55 for Jam vs Remot Kipas, got " + score,
                score < Constants.MATCH_THRESHOLD);
    }

    @Test
    public void watchAndRemoteWithoutPhotosAndSharedPlaceWordDoNotMatch() {
        Report jamHitam = buildReport(
                Report.TYPE_LOST, "Jam hitam", "Elektronik", "Hitam", "#1A1A1A",
                "Hilang di kantin pusat ITS", -7.2819, 112.7951);
        jamHitam.setMlLabels(Collections.emptyList());
        Report remotHitam = buildReport(
                Report.TYPE_FOUND, "Remot Kipas hitam", "Elektronik", "Hitam", "#1A1A1A",
                "Ditemukan di kantin pusat ITS", -7.2819, 112.7951);
        remotHitam.setMlLabels(Collections.emptyList());

        double score = SimilarityScorer.score(jamHitam, remotHitam);
        assertTrue("Expected no match when names disagree without specific photo evidence, got " + score,
                score < Constants.MATCH_THRESHOLD);
    }
}
