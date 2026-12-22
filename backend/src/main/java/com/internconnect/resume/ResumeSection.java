package com.internconnect.resume;

import jakarta.persistence.*;

@Entity
@Table(name = "resume_sections")
public class ResumeSection {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "resume_id", nullable = false)
    private Long resumeId;
    @Column(name = "section_key", nullable = false, length = 50)
    private String sectionKey;
    private String content;

    public Long getId() { return id; }
    public Long getResumeId() { return resumeId; }
    public void setResumeId(Long v) { this.resumeId = v; }
    public String getSectionKey() { return sectionKey; }
    public void setSectionKey(String v) { this.sectionKey = v; }
    public String getContent() { return content; }
    public void setContent(String v) { this.content = v; }
}
