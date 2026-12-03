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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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

    @Test
    void agendaVariosHorariosEmUmaOperacaoParaMesmoPaciente() {
        AgendaRepository agendaRepository = mock(AgendaRepository.class);
        AgendamentoRepository agendamentoRepository = mock(AgendamentoRepository.class);
        PacienteRepository pacienteRepository = mock(PacienteRepository.class);
        Paciente paciente = new Paciente();
        Agenda primeiro = new Agenda();
        Agenda segundo = new Agenda();
        primeiro.setStatus(StatusAgenda.DISPONIVEL);
        segundo.setStatus(StatusAgenda.DISPONIVEL);

        when(agendaRepository.findAllByIdInForUpdate(List.of(12L, 15L)))
                .thenReturn(List.of(primeiro, segundo));
        when(pacienteRepository.findById(3L)).thenReturn(Optional.of(paciente));
        AgendaService service = new AgendaService(agendaRepository, agendamentoRepository,
                mock(MedicoRepository.class), pacienteRepository, mock(ConsultaRepository.class),
                mock(ValorConsultaService.class));

        int agendados = service.agendarVarios(List.of(15L, 12L, 12L), 3L);

        assertEquals(2, agendados);
        assertEquals(StatusAgenda.AGENDADO, primeiro.getStatus());
        assertEquals(StatusAgenda.AGENDADO, segundo.getStatus());
        verify(agendamentoRepository).saveAll(argThat(agendamentos -> {
            List<Agendamento> criados = StreamSupport.stream(agendamentos.spliterator(), false).toList();
            assertEquals(2, criados.size());
            assertEquals(List.of(paciente, paciente),
                    criados.stream().map(Agendamento::getPaciente).toList());
            return true;
        }));
    }

    @Test
    void loteNaoReservaNenhumHorarioSeUmJaEstiverOcupado() {
        AgendaRepository agendaRepository = mock(AgendaRepository.class);
        AgendamentoRepository agendamentoRepository = mock(AgendamentoRepository.class);
        Agenda disponivel = new Agenda();
        Agenda ocupado = new Agenda();
        disponivel.setStatus(StatusAgenda.DISPONIVEL);
        ocupado.setStatus(StatusAgenda.AGENDADO);
        when(agendaRepository.findAllByIdInForUpdate(List.of(12L, 15L)))
                .thenReturn(List.of(disponivel, ocupado));
        AgendaService service = new AgendaService(agendaRepository, agendamentoRepository,
                mock(MedicoRepository.class), mock(PacienteRepository.class), mock(ConsultaRepository.class),
                mock(ValorConsultaService.class));

        assertThrows(IllegalStateException.class, () -> service.agendarVarios(List.of(12L, 15L), 3L));

        assertEquals(StatusAgenda.DISPONIVEL, disponivel.getStatus());
        verify(agendamentoRepository, never()).saveAll(any());
    }
}
