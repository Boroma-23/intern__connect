package com.internconnect.profile;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyRepository extends JpaRepository<Company, Long> {
    long countByVerifiedTrue();
}
