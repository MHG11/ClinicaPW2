package com.example.hospital.repository;

import com.example.hospital.model.Medico;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MedicoRepository extends JpaRepository<Medico, Long> {

    java.util.List<Medico> findByNomeContainingIgnoreCaseOrCrmContainingIgnoreCaseOrEspecialidadeContainingIgnoreCase(
            String nome, String crm, String especialidade);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Medico m where m.id = :id")
    Optional<Medico> findByIdForUpdate(@Param("id") Long id);
}
