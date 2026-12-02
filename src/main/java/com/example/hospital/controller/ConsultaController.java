package com.example.hospital.controller;

import com.example.hospital.model.Consulta;
import com.example.hospital.model.Medico;
import com.example.hospital.model.Paciente;
import com.example.hospital.model.Pessoa;
import com.example.hospital.model.Usuario;
import com.example.hospital.repository.ConsultaRepository;
import com.example.hospital.repository.UsuarioRepository;
import jakarta.transaction.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Locale;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Controller
@RequestMapping("consultas")
public class ConsultaController {

    private final ConsultaRepository repository;
    private final UsuarioRepository usuarioRepository;

    public ConsultaController(ConsultaRepository repository, UsuarioRepository usuarioRepository) {
        this.repository = repository;
        this.usuarioRepository = usuarioRepository;
    }

    @GetMapping("/list")
    public ModelAndView consultas(@AuthenticationPrincipal UserDetails usuarioLogado,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
                                  @RequestParam(required = false) String q,
                                  ModelMap model) {
        Usuario usuario = usuarioRepository.findByLogin(usuarioLogado.getUsername()).orElseThrow();
        Pessoa pessoa = usuario.getPessoa();
        List<Consulta> consultas;

        boolean administrativo = usuarioLogado.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")
                        || a.getAuthority().equals("ROLE_SECRETARIA"));

        if (pessoa instanceof Medico) {
            consultas = repository.findByMedicoId(pessoa.getId());
        } else if (pessoa instanceof Paciente) {
            consultas = repository.findByPacienteId(pessoa.getId());
        } else if (administrativo) {
            consultas = repository.findAll();
        } else {
            consultas = List.of();
        }

        if (dataInicio != null) {
            LocalDateTime inicio = dataInicio.atStartOfDay();
            consultas = consultas.stream().filter(c -> c.getData() != null && !c.getData().isBefore(inicio)).toList();
        }
        if (dataFim != null) {
            LocalDateTime fimExclusivo = dataFim.plusDays(1).atStartOfDay();
            consultas = consultas.stream().filter(c -> c.getData() != null && c.getData().isBefore(fimExclusivo)).toList();
        }
        String termo = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        if (!termo.isEmpty()) {
            consultas = consultas.stream()
                    .filter(c -> contem(c.getPaciente().getNome(), termo)
                            || contem(c.getMedico().getNome(), termo))
                    .toList();
        }

        model.addAttribute("consulta", consultas);
        model.addAttribute("medicoLogado", pessoa instanceof Medico);
        model.addAttribute("dataInicio", dataInicio);
        model.addAttribute("dataFim", dataFim);
        model.addAttribute("q", q);
        return new ModelAndView("consultas/list", model);
    }

    @PostMapping("/{id}/observacao")
    @Transactional
    public ModelAndView atualizarObservacao(@PathVariable Long id,
                                            @RequestParam(required = false) String observacao,
                                            @AuthenticationPrincipal UserDetails usuarioLogado,
                                            RedirectAttributes attributes) {
        Usuario usuario = usuarioRepository.findByLogin(usuarioLogado.getUsername()).orElseThrow();
        Consulta consulta = repository.findById(id).orElse(null);
        if (consulta == null) {
            attributes.addFlashAttribute("erro", "Consulta não encontrada.");
            return new ModelAndView("redirect:/consultas/list");
        }
        if (!(usuario.getPessoa() instanceof Medico medico)
                || !consulta.getMedico().getId().equals(medico.getId())) {
            throw new AccessDeniedException("Somente o médico responsável pode alterar a observação.");
        }
        if (observacao != null && observacao.length() > 255) {
            attributes.addFlashAttribute("erro", "A observação deve ter no máximo 255 caracteres.");
            return new ModelAndView("redirect:/consultas/list");
        }

        consulta.setObservacao(observacao == null || observacao.isBlank() ? null : observacao.trim());
        repository.save(consulta);
        attributes.addFlashAttribute("mensagem", "Observação da consulta salva com sucesso.");
        return new ModelAndView("redirect:/consultas/list");
    }

    private boolean contem(String valor, String termo) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(termo);
    }
}
