package com.example.fishertech;

public class ReportPost {
    public String name;
    public String category;
    public String description;
    public String additionalRemarks;
    public String timestamp;
    public String profileImageUrl;
    public String imageUrl;

    public ReportPost() {
        // Required for Firebase Realtime Database deserialization.
    }

    public ReportPost(String name, String category, String description, String additionalRemarks, String timestamp) {
        this(name, category, description, additionalRemarks, timestamp, null);
    }

    public ReportPost(String name, String category, String description, String additionalRemarks,
                      String timestamp, String profileImageUrl) {
        this.name = name;
        this.category = category;
        this.description = description;
        this.additionalRemarks = additionalRemarks;
        this.timestamp = timestamp;
        this.profileImageUrl = profileImageUrl;
    }

    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public String getAdditionalRemarks() { return additionalRemarks; }
    public String getTimestamp() { return timestamp; }
    public String getProfileImageUrl() { return profileImageUrl; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
}