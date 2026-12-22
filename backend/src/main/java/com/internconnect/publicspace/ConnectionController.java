package com.internconnect.publicspace;

import com.internconnect.auth.User;
import com.internconnect.auth.UserRepository;
import com.internconnect.common.ApiException;
import com.internconnect.common.ApiResponse;
import com.internconnect.config.JwtAuthFilter.AuthPrincipal;
import com.internconnect.notification.NotificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/v1/connections")
public class ConnectionController {
    private final ConnectionRepository connRepo;
    private final ConnectionRequestRepository reqRepo;
    private final UserRepository userRepo;
    private final NotificationService notifications;

    public ConnectionController(ConnectionRepository connRepo, ConnectionRequestRepository reqRepo,
                                UserRepository userRepo, NotificationService notifications) {
        this.connRepo = connRepo;
        this.reqRepo = reqRepo;
        this.userRepo = userRepo;
        this.notifications = notifications;
    }

    public record SendReq(@NotNull Long receiverId) {}

    @GetMapping("/search")
    public ApiResponse<List<Map<String, Object>>> search(@AuthenticationPrincipal AuthPrincipal p, @RequestParam String q) {
        List<Map<String, Object>> out = userRepo.searchStudents(p.userId(), q == null ? "" : q.trim()).stream().map(u -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("fullName", u.getFullName());
            return m;
        }).toList();
        return ApiResponse.ok(out);
    }

    @GetMapping
    public ApiResponse<List<Map<String, Object>>> listConnections(@AuthenticationPrincipal AuthPrincipal p) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Connection c : connRepo.findForUser(p.userId())) {
            Long otherId = c.getUserAId().equals(p.userId()) ? c.getUserBId() : c.getUserAId();
            User other = userRepo.findById(otherId).orElse(null);
            if (other != null) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("userId", other.getId());
                m.put("fullName", other.getFullName());
                m.put("connectedAt", c.getCreatedAt());
                out.add(m);
            }
        }
        return ApiResponse.ok(out);
    }

    @GetMapping("/requests/incoming")
    public ApiResponse<List<Map<String, Object>>> incoming(@AuthenticationPrincipal AuthPrincipal p) {
        List<Map<String, Object>> out = reqRepo.findByReceiverIdAndStatusOrderByCreatedAtDesc(p.userId(), "PENDING").stream().map(r -> {
            User sender = userRepo.findById(r.getSenderId()).orElse(null);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("senderId", r.getSenderId());
            m.put("senderName", sender != null ? sender.getFullName() : "Student");
            m.put("createdAt", r.getCreatedAt());
            return m;
        }).toList();
        return ApiResponse.ok(out);
    }

    @PostMapping("/requests")
    @Transactional
    public ApiResponse<ConnectionRequest> send(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody SendReq req) {
        if (req.receiverId().equals(p.userId())) throw ApiException.badRequest("Cannot connect with yourself.");
        if (!userRepo.existsById(req.receiverId())) throw ApiException.notFound("Student not found.");
        long a = Math.min(p.userId(), req.receiverId()), b = Math.max(p.userId(), req.receiverId());
        if (connRepo.findByUserAIdAndUserBId(a, b).isPresent()) throw ApiException.conflict("Already connected.");
        if (reqRepo.findBySenderIdAndReceiverId(p.userId(), req.receiverId()).isPresent()) {
            throw ApiException.conflict("Connection request already sent.");
        }
        ConnectionRequest cr = new ConnectionRequest();
        cr.setSenderId(p.userId());
        cr.setReceiverId(req.receiverId());
        cr = reqRepo.save(cr);
        notifications.notify(req.receiverId(), "SOCIAL", "New Connection Request", "A student sent you a connection request.");
        return ApiResponse.ok("Request sent.", cr);
    }

    @PostMapping("/requests/{id}/accept")
    @Transactional
    public ApiResponse<Void> accept(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) {
        ConnectionRequest cr = reqRepo.findById(id).orElseThrow(() -> ApiException.notFound("Request not found."));
        if (!cr.getReceiverId().equals(p.userId())) throw ApiException.forbidden("Access denied.");
        cr.setStatus("ACCEPTED");
        cr.setRespondedAt(Instant.now());
        reqRepo.save(cr);
        long a = Math.min(cr.getSenderId(), cr.getReceiverId()), b = Math.max(cr.getSenderId(), cr.getReceiverId());
        if (connRepo.findByUserAIdAndUserBId(a, b).isEmpty()) {
            Connection c = new Connection();
            c.setUserAId(a);
            c.setUserBId(b);
            connRepo.save(c);
        }
        notifications.notify(cr.getSenderId(), "SOCIAL", "Connection Accepted", "Your connection request was accepted.");
        return ApiResponse.ok("Connected.", null);
    }

    @PostMapping("/requests/{id}/reject")
    @Transactional
    public ApiResponse<Void> reject(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) {
        ConnectionRequest cr = reqRepo.findById(id).orElseThrow(() -> ApiException.notFound("Request not found."));
        if (!cr.getReceiverId().equals(p.userId())) throw ApiException.forbidden("Access denied.");
        cr.setStatus("REJECTED");
        cr.setRespondedAt(Instant.now());
        reqRepo.save(cr);
        return ApiResponse.ok("Request rejected.", null);
    }

    @DeleteMapping("/{otherUserId}")
    @Transactional
    public ApiResponse<Void> remove(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long otherUserId) {
        long a = Math.min(p.userId(), otherUserId), b = Math.max(p.userId(), otherUserId);
        connRepo.findByUserAIdAndUserBId(a, b).ifPresent(connRepo::delete);
        return ApiResponse.ok("Connection removed.", null);
    }
}
