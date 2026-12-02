package com.atendimento.project.repository;

import com.atendimento.project.entity.Solicitation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SolicitationRepository extends JpaRepository<Solicitation, Long> {

    List<Solicitation> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);
}
