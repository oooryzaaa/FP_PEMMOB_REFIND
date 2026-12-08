package com.refind.app.util;

public final class Constants {

    public static final String COLLECTION_USERS = "users";
    public static final String COLLECTION_ITEMS = "items";
    public static final String COLLECTION_REPORTS = "reports";
    public static final String COLLECTION_MATCHES = "matches";
    public static final String COLLECTION_CLAIMS = "claims";
    public static final String COLLECTION_NOTIFICATIONS = "notifications";
    /** Wrong claim answers per claimant and found report: {reportId}_{uid} -> count. */
    public static final String COLLECTION_CLAIM_ATTEMPTS = "claimAttempts";
    /** Subcollection under reports/{id} that only the reporter can read. */
    public static final String SUBCOLLECTION_PRIVATE = "private";
    public static final String DOC_VERIFICATION = "verification";

    public static final String EXTRA_REPORT_TYPE = "extra_report_type";
    public static final String EXTRA_REPORT_ID = "extra_report_id";
    public static final String EXTRA_PREFILL_ITEM_NAME = "extra_prefill_item_name";
    public static final String EXTRA_PREFILL_CATEGORY = "extra_prefill_category";
    public static final String EXTRA_PREFILL_COLOR = "extra_prefill_color";
    public static final String EXTRA_SOURCE_REPORT_NAME = "extra_source_report_name";
    public static final String EXTRA_SOURCE_LOST_REPORT_ID = "extra_source_lost_report_id";
    public static final String EXTRA_MATCH_ID = "extra_match_id";
    /** Report that opened this detail screen, so "Buka" on it goes back instead of looping. */
    public static final String EXTRA_PARENT_REPORT_ID = "extra_parent_report_id";
    /** Set when a report detail is opened from Kandidat cocok, so its match link goes back. */
    public static final String EXTRA_FROM_MATCH = "extra_from_match";
    /** Lost report the finder is answering with "Aku menemukan barang ini". */
    public static final String EXTRA_TARGET_LOST_ID = "extra_target_lost_id";
    public static final String EXTRA_ITEM_ID = "extra_item_id";
    public static final String EXTRA_NFC_TAG_ID = "extra_nfc_tag_id";
    public static final String EXTRA_NFC_SCAN_ONLY = "extra_nfc_scan_only";
    public static final String EXTRA_LATITUDE = "extra_latitude";
    public static final String EXTRA_LONGITUDE = "extra_longitude";

    public static final double DEFAULT_LATITUDE = -7.2819;
    public static final double DEFAULT_LONGITUDE = 112.7951;

    public static final double MATCH_THRESHOLD = 0.55;

    public static final String NFC_URI_PREFIX = "https://refind.app/i/";
    public static final String NFC_SCHEME_PREFIX = "refind://item/";

    private Constants() {
    }
}
