package com.example.hospital.services;

import com.example.hospital.model.Medico;
import com.example.hospital.model.ValorConsultaMedico;
import com.example.hospital.repository.MedicoRepository;
import com.example.hospital.repository.ValorConsultaMedicoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class ValorConsultaService {

    private static final BigDecimal VALOR_MAXIMO = new BigDecimal("99999999.99");

    private final MedicoRepository medicoRepository;
    private final ValorConsultaMedicoRepository valorRepository;

    public ValorConsultaService(MedicoRepository medicoRepository,
                                ValorConsultaMedicoRepository valorRepository) {
        this.medicoRepository = medicoRepository;
        this.valorRepository = valorRepository;
    }

    @Transactional
    public void registrarNovaVigencia(Long medicoId, BigDecimal valor, LocalDate vigenteDesde) {
        if (valor == null || valor.signum() < 0 || valor.compareTo(VALOR_MAXIMO) > 0
                || valor.scale() > 2) {
            throw new IllegalArgumentException("Informe um valor entre R$ 0,00 e R$ 99.999.999,99, com até duas casas decimais.");
        }
        if (vigenteDesde == null || vigenteDesde.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("A nova vigência deve começar hoje ou em uma data futura.");
        }

        Medico medico = medicoRepository.findByIdForUpdate(medicoId)
                .orElseThrow(() -> new IllegalArgumentException("Médico não encontrado."));
        ValorConsultaMedico ultimaVigencia = valorRepository
                .findTopByMedicoIdOrderByVigenteDesdeDesc(medicoId)
                .orElse(null);

        if (ultimaVigencia != null && !vigenteDesde.isAfter(ultimaVigencia.getVigenteDesde())) {
            throw new IllegalArgumentException("A nova vigência deve começar depois do último período cadastrado ("
                    + ultimaVigencia.getVigenteDesde() + ").");
        }

        if (ultimaVigencia != null && ultimaVigencia.getVigenteAte() == null) {
            ultimaVigencia.setVigenteAte(vigenteDesde.minusDays(1));
            valorRepository.save(ultimaVigencia);
        }

        ValorConsultaMedico novaVigencia = new ValorConsultaMedico();
        novaVigencia.setMedico(medico);
        novaVigencia.setValor(valor.setScale(2));
        novaVigencia.setVigenteDesde(vigenteDesde);
        novaVigencia.setVigenteAte(null);
        valorRepository.save(novaVigencia);
    }

    @Transactional(readOnly = true)
    public BigDecimal valorVigente(Long medicoId, LocalDate dataConsulta) {
        return valorRepository.findVigenteEm(medicoId, dataConsulta)
                .map(ValorConsultaMedico::getValor)
                .orElseThrow(() -> new IllegalStateException("Não há valor de consulta vigente para este médico em "
                        + dataConsulta + ". Cadastre uma tarifa com vigência até essa data."));
    }
}
