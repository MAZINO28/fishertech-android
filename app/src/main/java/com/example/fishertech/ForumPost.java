package com.example.fishertech;

public class ForumPost {
    private String postId, uid, name, message, timestamp, profileImageUrl;
    private long createdAt;

    public ForumPost(String uid, String name, String message, String timestamp, long createdAt) {
        this(uid, name, message, timestamp, createdAt, null);
    }

    public ForumPost(String uid, String name, String message, String timestamp, long createdAt,
                     String profileImageUrl) {
        this(null, uid, name, message, timestamp, createdAt, profileImageUrl);
    }

    public ForumPost(String postId, String uid, String name, String message, String timestamp,
                     long createdAt, String profileImageUrl) {
        this.postId = postId;
        this.uid = uid;
        this.name = name;
        this.message = message;
        this.timestamp = timestamp;
        this.createdAt = createdAt;
        this.profileImageUrl = profileImageUrl;
    }

    public String getPostId() { return postId; }
    public String getUid() { return uid; }
    public String getName() { return name; }
    public String getMessage() { return message; }
    public String getTimestamp() { return timestamp; }
    public long getCreatedAt() { return createdAt; }
    public String getProfileImageUrl() { return profileImageUrl; }
}