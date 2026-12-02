package com.example.hospital.services;

import com.example.hospital.model.Medico;
import com.example.hospital.model.ValorConsultaMedico;
import com.example.hospital.repository.MedicoRepository;
import com.example.hospital.repository.ValorConsultaMedicoRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ValorConsultaServiceTests {

    @Test
    void novaVigenciaEncerraAnteriorSemAlterarSeuValor() {
        MedicoRepository medicoRepository = mock(MedicoRepository.class);
        ValorConsultaMedicoRepository valorRepository = mock(ValorConsultaMedicoRepository.class);
        Medico medico = new Medico();
        LocalDate inicioAnterior = LocalDate.now().minusDays(10);
        ValorConsultaMedico anterior = new ValorConsultaMedico();
        anterior.setMedico(medico);
        anterior.setValor(new BigDecimal("125.00"));
        anterior.setVigenteDesde(inicioAnterior);

        when(medicoRepository.findByIdForUpdate(4L)).thenReturn(Optional.of(medico));
        when(valorRepository.findTopByMedicoIdOrderByVigenteDesdeDesc(4L)).thenReturn(Optional.of(anterior));
        ValorConsultaService service = new ValorConsultaService(medicoRepository, valorRepository);

        LocalDate novaData = LocalDate.now().plusDays(2);
        service.registrarNovaVigencia(4L, new BigDecimal("150.50"), novaData);

        assertEquals(new BigDecimal("125.00"), anterior.getValor());
        assertEquals(novaData.minusDays(1), anterior.getVigenteAte());
        verify(valorRepository, times(2)).save(any(ValorConsultaMedico.class));
    }

    @Test
    void novaVigenciaNaoPodeSobreporHistoricoExistente() {
        MedicoRepository medicoRepository = mock(MedicoRepository.class);
        ValorConsultaMedicoRepository valorRepository = mock(ValorConsultaMedicoRepository.class);
        ValorConsultaMedico anterior = new ValorConsultaMedico();
        anterior.setVigenteDesde(LocalDate.now().plusDays(5));

        when(medicoRepository.findByIdForUpdate(4L)).thenReturn(Optional.of(new Medico()));
        when(valorRepository.findTopByMedicoIdOrderByVigenteDesdeDesc(4L)).thenReturn(Optional.of(anterior));
        ValorConsultaService service = new ValorConsultaService(medicoRepository, valorRepository);

        assertThrows(IllegalArgumentException.class, () -> service.registrarNovaVigencia(
                4L, new BigDecimal("150.00"), LocalDate.now().plusDays(3)));
        verify(valorRepository, never()).save(any(ValorConsultaMedico.class));
    }

    @Test
    void valorDaConsultaEEscolhidoPelaDataDoAtendimento() {
        ValorConsultaMedicoRepository valorRepository = mock(ValorConsultaMedicoRepository.class);
        ValorConsultaMedico tarifa = new ValorConsultaMedico();
        tarifa.setValor(new BigDecimal("175.25"));
        LocalDate data = LocalDate.now().plusDays(1);
        when(valorRepository.findVigenteEm(4L, data)).thenReturn(Optional.of(tarifa));
        ValorConsultaService service = new ValorConsultaService(
                mock(MedicoRepository.class), valorRepository);

        assertEquals(new BigDecimal("175.25"), service.valorVigente(4L, data));
    }
}
