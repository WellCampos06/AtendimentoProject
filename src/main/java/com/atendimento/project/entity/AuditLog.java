package com.atendimento.project.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "audit_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String action;

    private Long userId;

    private Long targetId;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public AuditLog(String action, Long userId, Long targetId) {
        this.action = action;
        this.userId = userId;
        this.targetId = targetId;
        this.createdAt = LocalDateTime.now();
    }
}
