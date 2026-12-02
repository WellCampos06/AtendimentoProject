package com.atendimento.project;

import com.atendimento.project.entity.Solicitation;
import com.atendimento.project.entity.User;
import com.atendimento.project.entity.enums.Priority;
import com.atendimento.project.entity.enums.Role;
import com.atendimento.project.entity.enums.ServiceType;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

public final class TestData {
    private TestData() {
    }

    public static User user(Long id, Role role, String... states) {
        User user = new User("Usuário " + id, "user" + id + "@email.com", "hash", role, Set.of(states));
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    public static Solicitation completeDraft(User owner, String state) {
        Solicitation s = new Solicitation(owner);
        ReflectionTestUtils.setField(s, "id", 10L);
        s.fillBasicData(ServiceType.MAINTENANCE, "Trocar disjuntor", "Disjuntor desarmando toda hora na cozinha");
        s.fillAddress("01001000", "Praça da Sé", "Sé", "São Paulo", state, "100", null);
        s.fillConfirmation(Priority.MEDIUM, LocalDate.now().plusDays(5), new BigDecimal("80"), true);
        return s;
    }

    public static Solicitation submitted(User owner, String state) {
        Solicitation s = completeDraft(owner, state);
        s.submit();
        return s;
    }
}
