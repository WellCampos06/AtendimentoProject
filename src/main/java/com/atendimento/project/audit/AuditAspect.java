package com.atendimento.project.audit;

import com.atendimento.project.dto.Identifiable;
import com.atendimento.project.entity.AuditLog;
import com.atendimento.project.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditAspect {
    private final AuditLogRepository auditLogRepository;

    @AfterReturning(pointcut = "@annotation(audit)", returning = "result")
    public void register(Audit audit, Object result) {
        Long userId = currentUserId();
        Long targetId = result instanceof Identifiable identifiable ? identifiable.id() : null;

        auditLogRepository.save(new AuditLog(audit.value(), userId, targetId));
        log.info("[AUDIT] action={} userId={} targetId={}", audit.value(), userId, targetId);
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            return Long.valueOf(jwt.getSubject());
        }
        return null;
    }
}
