package com.refind.app.data.model;

import com.google.firebase.firestore.Exclude;

public class Item {

    private String id;
    private String ownerId;
    private String name;
    private String category;
    private String color;
    private String description;
    private String photoUrl;
    private String nfcTagId;
    private long createdAt;

    public Item() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(String ownerId) {
        this.ownerId = ownerId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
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
