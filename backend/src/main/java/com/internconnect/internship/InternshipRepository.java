package com.internconnect.internship;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.List;

public interface InternshipRepository extends JpaRepository<Internship, Long>, JpaSpecificationExecutor<Internship> {
    List<Internship> findByRecruiterIdOrderByCreatedAtDesc(Long recruiterId);
    List<Internship> findTop6ByStatusAndFeaturedTrueOrderByCreatedAtDesc(String status);
    List<Internship> findTop6ByStatusOrderByCreatedAtDesc(String status);
    List<Internship> findTop6ByStatusAndWorkModeOrderByCreatedAtDesc(String status, String workMode);
    List<Internship> findTop6ByStatusAndEmploymentTypeOrderByCreatedAtDesc(String status, String employmentType);
    long countByStatus(String status);
    long countByRecruiterId(Long recruiterId);
    long countByRecruiterIdAndStatus(Long recruiterId, String status);
    long countByCompanyIdAndStatus(Long companyId, String status);
    Page<Internship> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
