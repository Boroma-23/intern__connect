package com.internconnect.publicspace;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "comments")
public class Comment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "post_id", nullable = false)
    private Long postId;
    @Column(name = "author_id", nullable = false)
    private Long authorId;
    @Column(name = "parent_comment_id")
    private Long parentCommentId;
    @Column(nullable = false)
    private String content;
    @Column(nullable = false)
    private boolean deleted = false;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Long getPostId() { return postId; }
    public void setPostId(Long v) { this.postId = v; }
    public Long getAuthorId() { return authorId; }
    public void setAuthorId(Long v) { this.authorId = v; }
    public Long getParentCommentId() { return parentCommentId; }
    public void setParentCommentId(Long v) { this.parentCommentId = v; }
    public String getContent() { return content; }
    public void setContent(String v) { this.content = v; }
    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean v) { this.deleted = v; }
    public Instant getCreatedAt() { return createdAt; }
}
