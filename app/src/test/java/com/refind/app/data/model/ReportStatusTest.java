package com.refind.app.data.model;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ReportStatusTest {

    @Test
    public void onlyActiveOrMatchedReportsCanBeWithdrawn() {
        assertTrue(Report.canWithdraw(Report.STATUS_ACTIVE));
        assertTrue(Report.canWithdraw(Report.STATUS_MATCHED));
        assertFalse(Report.canWithdraw(Report.STATUS_CLAIMED));
        assertFalse(Report.canWithdraw(Report.STATUS_RETURNED));
        assertFalse(Report.canWithdraw(Report.STATUS_CANCELLED));
        assertFalse(Report.canWithdraw(null));
    }
}
