package com.refind.app.ui.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import com.refind.app.data.model.Report;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class ReportSearchFilterTest {

    private static Report report(String name, String category, String color, String description,
                                 String address) {
        Report report = new Report();
        report.setItemName(name);
        report.setCategory(category);
        report.setColor(color);
        report.setDescription(description);
        report.setAddress(address);
        return report;
    }

    private final Report wallet = report("Dompet kulit", "Aksesoris", "Hitam", "Isi KTP", null);
    private final Report phone = report("HP Samsung", "Elektronik", "Biru", null, "Perpustakaan ITS");
    private final Report keys = report("Kunci motor", "Kunci", null, "Gantungan dompet kecil", null);
    private final List<Report> all = Arrays.asList(wallet, phone, keys);

    @Test
    public void emptyOrBlankQueryReturnsSourceList() {
        assertSame(all, ReportViewModel.filter(all, ""));
        assertSame(all, ReportViewModel.filter(all, "   "));
        assertSame(all, ReportViewModel.filter(all, null));
    }

    @Test
    public void nullSourceStaysNull() {
        assertNull(ReportViewModel.filter(null, "dompet"));
    }

    @Test
    public void matchesNameAndDescriptionCaseInsensitive() {
        assertEquals(Arrays.asList(wallet, keys), ReportViewModel.filter(all, "DOMPET"));
    }

    @Test
    public void matchesCategoryColorAndLocation() {
        assertEquals(Arrays.asList(phone), ReportViewModel.filter(all, "elektronik"));
        assertEquals(Arrays.asList(wallet), ReportViewModel.filter(all, "hitam"));
        assertEquals(Arrays.asList(phone), ReportViewModel.filter(all, "perpustakaan ITS"));
    }

    @Test
    public void extraWhitespaceIsIgnoredAndAllWordsMustMatch() {
        assertEquals(Arrays.asList(wallet), ReportViewModel.filter(all, "  dompet    hitam "));
        assertEquals(0, ReportViewModel.filter(all, "dompet biru").size());
    }

    @Test
    public void normalizeCollapsesWhitespace() {
        assertEquals("dompet hitam", ReportViewModel.normalize("\tDompet \n  HITAM  "));
    }
}
