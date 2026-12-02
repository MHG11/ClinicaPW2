package com.example.hospital.repository;

import com.example.hospital.model.ValorConsultaMedico;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ValorConsultaMedicoRepository extends JpaRepository<ValorConsultaMedico, Long> {

    List<ValorConsultaMedico> findAllByOrderByMedicoNomeAscVigenteDesdeDesc();

    Optional<ValorConsultaMedico> findTopByMedicoIdOrderByVigenteDesdeDesc(Long medicoId);

    @Query("""
            select v from ValorConsultaMedico v
            where v.medico.id = :medicoId
              and v.vigenteDesde <= :data
              and (v.vigenteAte is null or v.vigenteAte >= :data)
            order by v.vigenteDesde desc
            """)
    Optional<ValorConsultaMedico> findVigenteEm(
            @Param("medicoId") Long medicoId,
            @Param("data") LocalDate data);
}
