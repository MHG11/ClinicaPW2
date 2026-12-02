package com.example.hospital.services;

import com.example.hospital.model.Agenda;
import com.example.hospital.model.Agendamento;
import com.example.hospital.model.Consulta;
import com.example.hospital.model.Medico;
import com.example.hospital.model.Paciente;
import com.example.hospital.model.StatusAgenda;
import com.example.hospital.model.StatusAgendamento;
import com.example.hospital.repository.AgendaRepository;
import com.example.hospital.repository.AgendamentoRepository;
import com.example.hospital.repository.ConsultaRepository;
import com.example.hospital.repository.MedicoRepository;
import com.example.hospital.repository.PacienteRepository;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AgendaServiceTests {

    @Test
    void geraBlocosPartindoDoHorarioInicialInformado() {
        AgendaRepository agendaRepository = mock(AgendaRepository.class);
        MedicoRepository medicoRepository = mock(MedicoRepository.class);
        LocalDate data = LocalDate.now().plusDays(3);

        when(medicoRepository.findById(1L)).thenReturn(Optional.of(new Medico()));
        when(agendaRepository.findByMedicoIdAndDataHoraBetween(eq(1L), any(LocalDateTime.class),
                any(LocalDateTime.class))).thenReturn(List.of());

        AgendaService service = new AgendaService(
                agendaRepository,
                mock(AgendamentoRepository.class),
                medicoRepository,
                mock(PacienteRepository.class),
                mock(ConsultaRepository.class),
                mock(ValorConsultaService.class));

        AgendaService.ResultadoDisponibilidade resultado = service.cadastrarHorarios(
                1L,
                data,
                data,
                Set.of(data.getDayOfWeek()),
                LocalTime.of(8, 0),
                LocalTime.of(10, 0),
                30);

        assertEquals(4, resultado.criados());
        verify(agendaRepository).saveAll(argThat(horarios -> {
            List<LocalTime> horasGeradas = StreamSupport.stream(horarios.spliterator(), false)
                    .map(Agenda::getDataHora)
                    .map(LocalDateTime::toLocalTime)
                    .toList();
            assertEquals(List.of(
                    LocalTime.of(8, 0),
                    LocalTime.of(8, 30),
                    LocalTime.of(9, 0),
                    LocalTime.of(9, 30)), horasGeradas);
            return true;
        }));
    }

    @Test
    void confirmacaoRegistraNaConsultaUmaCopiaDaTarifaVigente() {
        AgendaRepository agendaRepository = mock(AgendaRepository.class);
        AgendamentoRepository agendamentoRepository = mock(AgendamentoRepository.class);
        ConsultaRepository consultaRepository = mock(ConsultaRepository.class);
        ValorConsultaService valorConsultaService = mock(ValorConsultaService.class);

        Medico medico = new Medico();
        medico.setId(7L);
        Paciente paciente = new Paciente();
        Agenda agenda = new Agenda();
        agenda.setMedico(medico);
        agenda.setDataHora(LocalDateTime.now().plusDays(1));
        agenda.setStatus(StatusAgenda.AGENDADO);
        Agendamento agendamento = new Agendamento();
        agendamento.setAgenda(agenda);
        agendamento.setPaciente(paciente);
        agendamento.setStatus(StatusAgendamento.AGENDADO);

        when(agendamentoRepository.findByIdForUpdate(88L)).thenReturn(Optional.of(agendamento));
        when(valorConsultaService.valorVigente(7L, agenda.getDataHora().toLocalDate()))
                .thenReturn(new BigDecimal("180.75"));
        AgendaService service = new AgendaService(agendaRepository, agendamentoRepository,
                mock(MedicoRepository.class), mock(PacienteRepository.class), consultaRepository,
                valorConsultaService);

        service.confirmarPresenca(88L);

        ArgumentCaptor<Consulta> consulta = ArgumentCaptor.forClass(Consulta.class);
        verify(consultaRepository).save(consulta.capture());
        assertEquals(new BigDecimal("180.75"), consulta.getValue().getValor());
        assertEquals(new BigDecimal("180.75"), agendamento.getValor());
        assertEquals(StatusAgendamento.REALIZADO, agendamento.getStatus());
    }
}
