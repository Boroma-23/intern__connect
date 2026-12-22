package com.internconnect.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;

public interface ApplicationRepository extends JpaRepository<Application, Long> {
    boolean existsByInternshipIdAndStudentId(Long internshipId, Long studentId);
    long countByInternshipId(Long internshipId);
    long countByStudentId(Long studentId);
    long countByStudentIdAndAppliedAtGreaterThanEqual(Long studentId, Instant after);
    Page<Application> findByStudentIdOrderByAppliedAtDesc(Long studentId, Pageable pageable);
    List<Application> findByStudentId(Long studentId);

    @Query("SELECT a FROM Application a JOIN Internship i ON a.internshipId = i.id WHERE i.recruiterId = :recruiterId ORDER BY a.appliedAt DESC")
    List<Application> findForRecruiter(@Param("recruiterId") Long recruiterId);

    @Query("SELECT COUNT(a) FROM Application a JOIN Internship i ON a.internshipId = i.id WHERE i.recruiterId = :recruiterId")
    long countForRecruiter(@Param("recruiterId") Long recruiterId);

    @Query("SELECT COUNT(a) FROM Application a JOIN Internship i ON a.internshipId = i.id WHERE i.recruiterId = :recruiterId AND a.status = :status")
    long countForRecruiterByStatus(@Param("recruiterId") Long recruiterId, @Param("status") String status);
}
