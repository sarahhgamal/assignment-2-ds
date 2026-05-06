package com.marketplace.notification.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Who this notification belongs to
    @Column(nullable = false)
    private Long userId;

    // CUSTOMER or PROVIDER
    @Column(nullable = false)
    private String userType;

    // The actual message
    @Column(nullable = false)
    private String message;

    // BOOKING_CONFIRMED, BOOKING_REJECTED
    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    // read or unread
    @Column(nullable = false)
    private boolean read = false;

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUserType() { return userType; }
    public void setUserType(String userType) { this.userType = userType; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
}