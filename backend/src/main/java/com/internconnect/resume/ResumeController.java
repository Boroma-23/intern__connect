package com.internconnect.resume;

import com.internconnect.auth.OtpService;
import com.internconnect.auth.User;
import com.internconnect.auth.UserRepository;
import com.internconnect.common.ApiException;
import com.internconnect.common.ApiResponse;
import com.internconnect.common.AuditService;
import com.internconnect.config.AppProperties;
import com.internconnect.config.JwtAuthFilter.AuthPrincipal;
import com.internconnect.subscription.Payment;
import com.internconnect.subscription.PaymentRepository;
import com.internconnect.subscription.RazorpayClientService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/resumes")
@PreAuthorize("hasRole('STUDENT')")
public class ResumeController {
    private final ResumeRepository resumeRepo;
    private final ResumeSectionRepository sectionRepo;
    private final ResumePdfService pdfService;
    private final OtpService otpService;
    private final UserRepository userRepo;
    private final PaymentRepository paymentRepo;
    private final RazorpayClientService razorpay;
    private final AppProperties props;
    private final AuditService audit;

    public ResumeController(ResumeRepository resumeRepo, ResumeSectionRepository sectionRepo,
                            ResumePdfService pdfService, OtpService otpService, UserRepository userRepo,
                            PaymentRepository paymentRepo, RazorpayClientService razorpay,
                            AppProperties props, AuditService audit) {
        this.resumeRepo = resumeRepo;
        this.sectionRepo = sectionRepo;
        this.pdfService = pdfService;
        this.otpService = otpService;
        this.userRepo = userRepo;
        this.paymentRepo = paymentRepo;
        this.razorpay = razorpay;
        this.props = props;
        this.audit = audit;
    }

    public record SaveResumeReq(Long id, @NotBlank String title, String template, Map<String, String> sections) {}
    public record ExportPdfReq(@NotBlank String otp, @NotNull Long paymentId) {}

    @GetMapping("/my")
    public ApiResponse<List<Map<String, Object>>> myResumes(@AuthenticationPrincipal AuthPrincipal p) {
        return ApiResponse.ok(resumeRepo.findByUserIdOrderByUpdatedAtDesc(p.userId()).stream().map(this::toDto).toList());
    }

    @PostMapping
    @Transactional
    public ApiResponse<Map<String, Object>> save(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody SaveResumeReq req) {
        if (req.sections() != null) {
            if (req.sections().size() > 20) throw ApiException.badRequest("A resume may contain at most 20 sections.");
            for (Map.Entry<String, String> entry : req.sections().entrySet()) {
                if (entry.getKey() == null || !entry.getKey().matches("[A-Za-z][A-Za-z0-9_-]{0,49}")) {
                    throw ApiException.badRequest("Invalid resume section key.");
                }
                if (entry.getValue() != null && entry.getValue().length() > 20000) {
                    throw ApiException.badRequest("Resume section content exceeds the 20,000 character limit.");
                }
            }
        }
        Resume r;
        if (req.id() != null) {
            r = resumeRepo.findById(req.id()).orElseThrow(() -> ApiException.notFound("Resume not found."));
            if (!r.getUserId().equals(p.userId())) throw ApiException.forbidden("Access denied.");
        } else {
            r = new Resume();
            r.setUserId(p.userId());
        }
        r.setTitle(req.title().trim());
        r.setTemplate(Set.of("classic", "modern", "compact").contains(req.template()) ? req.template() : "classic");
        r = resumeRepo.save(r);

        if (req.sections() != null) {
            final Long rid = r.getId();
            req.sections().forEach((k, v) -> {
                ResumeSection sec = sectionRepo.findByResumeIdAndSectionKey(rid, k).orElseGet(() -> {
                    ResumeSection ns = new ResumeSection();
                    ns.setResumeId(rid);
                    ns.setSectionKey(k);
                    return ns;
                });
                sec.setContent(v);
                sectionRepo.save(sec);
            });
        }
        return ApiResponse.ok("Resume saved.", toDto(r));
    }

    @PostMapping("/{id}/export/request-otp")
    @Transactional
    public ApiResponse<Void> requestExportOtp(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) {
        ownedResume(p, id);
        User u = userRepo.findById(p.userId()).orElseThrow();
        otpService.issueOtp(u.getId(), u.getEmail(), "RESUME_EXPORT", false, "InternConnect Resume PDF Export Verification");
        return ApiResponse.ok("OTP sent to your registered email.", null);
    }

    @PostMapping("/{id}/export/order")
    @Transactional
    public ApiResponse<Map<String, Object>> createExportOrder(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) {
        ownedResume(p, id);
        int amountPaise = props.getRazorpay().getResumeExportPricePaise();
        String orderId = razorpay.createOrder(amountPaise, "INR", "res-" + id + "-" + System.currentTimeMillis());

        Payment pay = new Payment();
        pay.setUserId(p.userId());
        pay.setPurpose("RESUME_EXPORT");
        pay.setReferenceCode(String.valueOf(id));
        pay.setAmountPaise(amountPaise);
        pay.setRazorpayOrderId(orderId);
        pay.setStatus("CREATED");
        pay = paymentRepo.save(pay);

        return ApiResponse.ok(Map.of(
                "paymentId", pay.getId(),
                "razorpayOrderId", orderId,
                "razorpayKeyId", razorpay.getKeyId(),
                "amountPaise", amountPaise
        ));
    }

    @PostMapping("/{id}/export/pdf")
    @Transactional
    public ResponseEntity<byte[]> exportPdf(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id,
                                            @Valid @RequestBody ExportPdfReq req, HttpServletRequest http) throws Exception {
        Resume r = ownedResume(p, id);
        Payment pay = paymentRepo.findById(req.paymentId()).orElseThrow(() -> ApiException.notFound("Payment not found."));
        if (!pay.getUserId().equals(p.userId()) || !"RESUME_EXPORT".equals(pay.getPurpose())
                || !String.valueOf(id).equals(pay.getReferenceCode()) || !"CAPTURED".equals(pay.getStatus())) {
            throw ApiException.forbidden("A verified ₹50 payment for this resume is required before downloading the PDF.");
        }
        User u = userRepo.findById(p.userId()).orElseThrow();
        otpService.verifyLatest(u.getEmail(), "RESUME_EXPORT", req.otp());

        Map<String, String> sections = new LinkedHashMap<>();
        sectionRepo.findByResumeId(r.getId()).forEach(s -> sections.put(s.getSectionKey(), s.getContent()));
        byte[] pdf = pdfService.generatePdf(r, sections);

        audit.record(u.getId(), u.getEmail(), "RESUME_PDF_EXPORTED", "RESUME", String.valueOf(id), http.getRemoteAddr(), "PaymentId=" + pay.getId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"internconnect-resume-" + id + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    private Resume ownedResume(AuthPrincipal p, Long id) {
        Resume r = resumeRepo.findById(id).orElseThrow(() -> ApiException.notFound("Resume not found."));
        if (!r.getUserId().equals(p.userId())) throw ApiException.forbidden("Access denied.");
        return r;
    }

    private Map<String, Object> toDto(Resume r) {
        Map<String, String> sections = new LinkedHashMap<>();
        sectionRepo.findByResumeId(r.getId()).forEach(s -> sections.put(s.getSectionKey(), s.getContent()));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("title", r.getTitle());
        m.put("template", r.getTemplate());
        m.put("sections", sections);
        m.put("updatedAt", r.getUpdatedAt());
        return m;
    }
}
