package com.internconnect.resume;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ResumeSectionRepository extends JpaRepository<ResumeSection, Long> {
    List<ResumeSection> findByResumeId(Long resumeId);
    Optional<ResumeSection> findByResumeIdAndSectionKey(Long resumeId, String key);
}
