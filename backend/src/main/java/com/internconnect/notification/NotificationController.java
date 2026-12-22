package com.internconnect.notification;

import com.internconnect.common.ApiException;
import com.internconnect.common.ApiResponse;
import com.internconnect.common.PageResponse;
import com.internconnect.config.JwtAuthFilter.AuthPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final NotificationRepository repo;
    public NotificationController(NotificationRepository repo) { this.repo = repo; }

    @GetMapping
    public ApiResponse<PageResponse<Notification>> list(
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pr = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));
        Page<Notification> result = unreadOnly
                ? repo.findByUserIdAndReadFalseOrderByCreatedAtDesc(principal.userId(), pr)
                : repo.findByUserIdOrderByCreatedAtDesc(principal.userId(), pr);
        return ApiResponse.ok(PageResponse.from(result));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Long>> unreadCount(@AuthenticationPrincipal AuthPrincipal principal) {
        return ApiResponse.ok(Map.of("count", repo.countByUserIdAndReadFalse(principal.userId())));
    }

    @PatchMapping("/{id}/read")
    @Transactional
    public ApiResponse<Notification> markRead(@AuthenticationPrincipal AuthPrincipal principal, @PathVariable Long id) {
        Notification n = repo.findById(id).orElseThrow(() -> ApiException.notFound("Notification not found."));
        if (!n.getUserId().equals(principal.userId())) throw ApiException.forbidden("Access denied.");
        n.setRead(true);
        return ApiResponse.ok(repo.save(n));
    }

    @PostMapping("/read-all")
    @Transactional
    public ApiResponse<Void> markAllRead(@AuthenticationPrincipal AuthPrincipal principal) {
        var unread = repo.findByUserIdAndReadFalseOrderByCreatedAtDesc(principal.userId(), PageRequest.of(0, 500));
        unread.forEach(n -> n.setRead(true));
        repo.saveAll(unread.getContent());
        return ApiResponse.ok("All notifications marked as read.", null);
    }
}
