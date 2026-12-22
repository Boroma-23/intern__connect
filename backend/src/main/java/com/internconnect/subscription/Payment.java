package com.internconnect.subscription;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "payments")
public class Payment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_id", nullable = false)
    private Long userId;
    @Column(nullable = false, length = 30)
    private String purpose;
    @Column(name = "reference_code", length = 80)
    private String referenceCode;
    @Column(name = "amount_paise", nullable = false)
    private int amountPaise;
    @Column(nullable = false, length = 8)
    private String currency = "INR";
    @Column(name = "razorpay_order_id", unique = true, length = 100)
    private String razorpayOrderId;
    @Column(name = "razorpay_payment_id", unique = true, length = 100)
    private String razorpayPaymentId;
    @Column(name = "razorpay_signature", length = 256)
    private String razorpaySignature;
    @Column(nullable = false, length = 24)
    private String status = "CREATED";
    @Column(name = "invoice_number", length = 60)
    private String invoiceNumber;
    @Column(name = "failure_reason", length = 400)
    private String failureReason;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate void onUpdate() { this.updatedAt = Instant.now(); }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long v) { this.userId = v; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String v) { this.purpose = v; }
    public String getReferenceCode() { return referenceCode; }
    public void setReferenceCode(String v) { this.referenceCode = v; }
    public int getAmountPaise() { return amountPaise; }
    public void setAmountPaise(int v) { this.amountPaise = v; }
    public String getCurrency() { return currency; }
    public String getRazorpayOrderId() { return razorpayOrderId; }
    public void setRazorpayOrderId(String v) { this.razorpayOrderId = v; }
    public String getRazorpayPaymentId() { return razorpayPaymentId; }
    public void setRazorpayPaymentId(String v) { this.razorpayPaymentId = v; }
    public String getRazorpaySignature() { return razorpaySignature; }
    public void setRazorpaySignature(String v) { this.razorpaySignature = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public void setInvoiceNumber(String v) { this.invoiceNumber = v; }
    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String v) { this.failureReason = v; }
    public Instant getCreatedAt() { return createdAt; }
}
