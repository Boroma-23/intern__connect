package com.internconnect.publicspace;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "app_settings")
public class AppSetting {
    @Id @Column(name = "setting_key", length = 80)
    private String settingKey;
    @Column(name = "setting_value", nullable = false)
    private String settingValue;
    @Column(length = 300)
    private String description;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public String getSettingKey() { return settingKey; }
    public String getSettingValue() { return settingValue; }
    public void setSettingValue(String v) { this.settingValue = v; }
}
