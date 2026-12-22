package com.internconnect.subscription;

import jakarta.persistence.*;

@Entity
@Table(name = "subscription_plans")
public class SubscriptionPlan {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 20)
    private String code;
    @Column(nullable = false, length = 60)
    private String name;
    @Column(name = "price_inr", nullable = false)
    private int priceInr;
    @Column(name = "monthly_limit", nullable = false)
    private int monthlyLimit;
    @Column(length = 300)
    private String description;
    @Column(nullable = false)
    private boolean active = true;

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String v) { this.code = v; }
    public String getName() { return name; }
    public void setName(String v) { this.name = v; }
    public int getPriceInr() { return priceInr; }
    public void setPriceInr(int v) { this.priceInr = v; }
    public int getMonthlyLimit() { return monthlyLimit; }
    public void setMonthlyLimit(int v) { this.monthlyLimit = v; }
    public String getDescription() { return description; }
    public void setDescription(String v) { this.description = v; }
    public boolean isActive() { return active; }
}
