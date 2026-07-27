package com.autolink.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 15)
    private String phone;

    // ===== Rating aggregate (updated whenever a driver rates this passenger) =====
    @Column(name = "rating_sum")
    private Long ratingSum = 0L;

    @Column(name = "rating_count")
    private Integer ratingCount = 0;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Transient
    public Double getAverageRating() {
        if (ratingCount == null || ratingCount == 0) return null;
        return Math.round((ratingSum / (double) ratingCount) * 10) / 10.0;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
