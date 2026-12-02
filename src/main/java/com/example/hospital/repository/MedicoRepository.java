package com.example.hospital.repository;

import com.example.hospital.model.Medico;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MedicoRepository extends JpaRepository<Medico, Long> {

    java.util.List<Medico> findByNomeContainingIgnoreCaseOrCrmContainingIgnoreCaseOrEspecialidadeContainingIgnoreCase(
            String nome, String crm, String especialidade);
}
