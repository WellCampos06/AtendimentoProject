package com.atendimento.project.entity;

import com.atendimento.project.entity.enums.Role;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_coverage_states", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "state", length = 2)
    private Set<String> coverageStates = new HashSet<>();

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public User(String name, String email, String encodedPassword, Role role, Set<String> coverageStates) {
        this.name = name;
        this.email = email;
        this.password = encodedPassword;
        this.role = role;
        this.coverageStates = new HashSet<>(coverageStates);
        this.createdAt = LocalDateTime.now();
    }

    public boolean covers(String state) {
        return role == Role.ADMIN || coverageStates.contains(state);
    }
}
