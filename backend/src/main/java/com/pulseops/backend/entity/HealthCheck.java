package com.pulseops.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "health_checks")
public class HealthCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_id", nullable = false)
    private MonitoredService monitoredService;

    @Column(nullable = false, length = 16)
    private String status;

    private Integer responseTimeMs;

    @Column(length = 1000)
    private String message;

    private Integer httpStatus;

    @Column(nullable = false, updatable = false)
    private LocalDateTime checkedAt;

    public HealthCheck() {
    }

    @PrePersist
    public void prePersist() {
        checkedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public MonitoredService getMonitoredService() {
        return monitoredService;
    }

    public String getStatus() {
        return status;
    }

    public Integer getResponseTimeMs() {
        return responseTimeMs;
    }

    public String getMessage() {
        return message;
    }

    public Integer getHttpStatus() {
        return httpStatus;
    }

    public LocalDateTime getCheckedAt() {
        return checkedAt;
    }

    public void setMonitoredService(MonitoredService monitoredService) {
        this.monitoredService = monitoredService;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setResponseTimeMs(Integer responseTimeMs) {
        this.responseTimeMs = responseTimeMs;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public void setHttpStatus(Integer httpStatus) {
        this.httpStatus = httpStatus;
    }
}
