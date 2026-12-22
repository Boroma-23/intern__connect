package com.internconnect.internship;

import com.internconnect.common.ApiException;
import com.internconnect.common.ApiResponse;
import com.internconnect.config.JwtAuthFilter.AuthPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/saved-internships")
public class SavedInternshipController {
    private final SavedInternshipRepository savedRepo;
    private final InternshipRepository internshipRepo;
    private final InternshipController internshipController;

    public SavedInternshipController(SavedInternshipRepository savedRepo, InternshipRepository internshipRepo,
                                     InternshipController internshipController) {
        this.savedRepo = savedRepo;
        this.internshipRepo = internshipRepo;
        this.internshipController = internshipController;
    }

    @GetMapping
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<List<Map<String, Object>>> list(@AuthenticationPrincipal AuthPrincipal p) {
        List<Long> ids = savedRepo.findByStudentIdOrderByCreatedAtDesc(p.userId()).stream()
                .map(SavedInternship::getInternshipId).toList();
        return ApiResponse.ok(internshipController.toDtos(internshipRepo.findAllById(ids), p.userId()));
    }

    @PostMapping("/{internshipId}")
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional
    public ApiResponse<Void> save(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long internshipId) {
        if (!internshipRepo.existsById(internshipId)) throw ApiException.notFound("Internship not found.");
        if (!savedRepo.existsByStudentIdAndInternshipId(p.userId(), internshipId)) {
            SavedInternship s = new SavedInternship();
            s.setStudentId(p.userId());
            s.setInternshipId(internshipId);
            savedRepo.save(s);
        }
        return ApiResponse.ok("Saved.", null);
    }

    @DeleteMapping("/{internshipId}")
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional
    public ApiResponse<Void> remove(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long internshipId) {
        savedRepo.findByStudentIdAndInternshipId(p.userId(), internshipId).ifPresent(savedRepo::delete);
        return ApiResponse.ok("Removed.", null);
    }
}
