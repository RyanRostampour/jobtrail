package dev.jobtrail.resume;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** A user's resume text; at most one per user. */
@Entity
@Table(name = "resume")
public class Resume {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true, updatable = false)
    private Long ownerId;

    @Column(nullable = false, length = 20000)
    private String content;

    @Column(nullable = false)
    private Instant updatedAt;

    protected Resume() {}

    public Resume(Long ownerId, String content) {
        this.ownerId = ownerId;
        this.content = content;
    }

    @PrePersist @PreUpdate
    void touch() { updatedAt = Instant.now().truncatedTo(ChronoUnit.MICROS); }

    public Long getOwnerId() { return ownerId; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public Instant getUpdatedAt() { return updatedAt; }
}
