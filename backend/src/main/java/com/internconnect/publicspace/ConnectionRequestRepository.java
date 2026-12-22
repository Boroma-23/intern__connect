package com.internconnect.publicspace;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ConnectionRequestRepository extends JpaRepository<ConnectionRequest, Long> {
    List<ConnectionRequest> findByReceiverIdAndStatusOrderByCreatedAtDesc(Long receiverId, String status);
    Optional<ConnectionRequest> findBySenderIdAndReceiverId(Long senderId, Long receiverId);
}
