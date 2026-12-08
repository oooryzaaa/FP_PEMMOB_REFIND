package com.refind.app.data.model;

import com.google.firebase.firestore.Exclude;

import java.util.ArrayList;
import java.util.List;

public class Report {

    public static final String TYPE_LOST = "LOST";
    public static final String TYPE_FOUND = "FOUND";

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_MATCHED = "MATCHED";
    public static final String STATUS_CLAIMED = "CLAIMED";
    public static final String STATUS_RETURNED = "RETURNED";
    public static final String STATUS_EXPIRED = "EXPIRED";
    /** Withdrawn by the reporter: hidden from lists and never matched again. */
    public static final String STATUS_CLOSED = "CLOSED";
    /** Legacy withdrawn status kept for compatibility with existing documents and tests. */
    public static final String STATUS_CANCELLED = "CANCELLED";

    private String id;
    private String type;
    private String reporterId;
    private String reporterName;
    private String itemName;
    private String category;
    private String color;
    private String description;
    private String photoUrl;
    private String nfcTagId;
    private double latitude;
    private double longitude;
    private String address;
    private long occurredAt;
    private String verificationQuestion;
    private String sourceLostReportId;
    /**
     * Finder's verification answer. Local only: it is written to
     * {@code reports/{id}/private/verification} by the repository, never to the public report.
     */
    @Exclude
    private String verificationAnswer;
    private String status;
    private List<String> mlLabels = new ArrayList<>();
    private String dominantColorHex;
    private long createdAt;

    public Report() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getReporterId() {
        return reporterId;
    }

    public void setReporterId(String reporterId) {
        this.reporterId = reporterId;
    }

    public String getReporterName() {
        return reporterName;
    }

    public void setReporterName(String reporterName) {
        this.reporterName = reporterName;
    }

    public String getItemName() {
        return itemName;
    }

    public void setItemName(String itemName) {
        this.itemName = itemName;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getPhotoUrl() {
        return photoUrl;
    }

    public void setPhotoUrl(String photoUrl) {
        this.photoUrl = photoUrl;
    }

    public String getNfcTagId() {
        return nfcTagId;
    }

    public void setNfcTagId(String nfcTagId) {
        this.nfcTagId = nfcTagId;
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public long getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(long occurredAt) {
        this.occurredAt = occurredAt;
    }

    public String getVerificationQuestion() {
        return verificationQuestion;
    }

    public void setVerificationQuestion(String verificationQuestion) {
        this.verificationQuestion = verificationQuestion;
    }

    public String getSourceLostReportId() {
        return sourceLostReportId;
    }

    public void setSourceLostReportId(String sourceLostReportId) {
        this.sourceLostReportId = sourceLostReportId;
    }

    @Exclude
    public String getVerificationAnswer() {
        return verificationAnswer;
    }

    @Exclude
    public void setVerificationAnswer(String verificationAnswer) {
        this.verificationAnswer = verificationAnswer;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public static boolean canWithdraw(String status) {
        return isActiveOrMatched(status);
    }

    public static boolean isActiveOrMatched(String status) {
        return STATUS_ACTIVE.equals(status) || STATUS_MATCHED.equals(status);
    }

    public List<String> getMlLabels() {
        return mlLabels;
    }

    public void setMlLabels(List<String> mlLabels) {
        this.mlLabels = mlLabels == null ? new ArrayList<>() : mlLabels;
    }

    public String getDominantColorHex() {
        return dominantColorHex;
    }

    public void setDominantColorHex(String dominantColorHex) {
        this.dominantColorHex = dominantColorHex;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    /** True when the photo could not be uploaded. Local only: never written to Firestore. */
    @Exclude
    private boolean photoUploadFailed;

    @Exclude
    public boolean isPhotoUploadFailed() {
        return photoUploadFailed;
    }

    @Exclude
    public void setPhotoUploadFailed(boolean photoUploadFailed) {
        this.photoUploadFailed = photoUploadFailed;
    }
}
