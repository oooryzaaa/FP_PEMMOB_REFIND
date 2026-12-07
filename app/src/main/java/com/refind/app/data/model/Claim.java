package com.refind.app.data.model;

public class Claim {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_COMPLETED = "COMPLETED";

    private String id;
    private String matchId;
    private String reportId;
    private String ownerId;
    private String finderId;
    private int attempts;
    /** Claimant's answer, normalized; checked by Firestore rules against the private answer. */
    private String answer;
    private String status;
    private boolean ownerFingerprintVerified;
    private boolean finderFingerprintVerified;
    private long createdAt;

    public Claim() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getMatchId() {
        return matchId;
    }

    public void setMatchId(String matchId) {
        this.matchId = matchId;
    }

    public String getReportId() {
        return reportId;
    }

    public void setReportId(String reportId) {
        this.reportId = reportId;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(String ownerId) {
        this.ownerId = ownerId;
    }

    public String getFinderId() {
        return finderId;
    }

    public void setFinderId(String finderId) {
        this.finderId = finderId;
    }

    public int getAttempts() {
        return attempts;
    }

    public void setAttempts(int attempts) {
        this.attempts = attempts;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isOwnerFingerprintVerified() {
        return ownerFingerprintVerified;
    }

    public void setOwnerFingerprintVerified(boolean ownerFingerprintVerified) {
        this.ownerFingerprintVerified = ownerFingerprintVerified;
    }

    public boolean isFinderFingerprintVerified() {
        return finderFingerprintVerified;
    }

    public void setFinderFingerprintVerified(boolean finderFingerprintVerified) {
        this.finderFingerprintVerified = finderFingerprintVerified;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }
}
