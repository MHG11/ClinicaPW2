package com.example.hospital.controller;

import com.example.hospital.model.Paciente;
import com.example.hospital.model.Medico;
import com.example.hospital.model.StatusAgendamento;
import com.example.hospital.model.Usuario;
import com.example.hospital.repository.AgendamentoRepository;
import com.example.hospital.repository.PacienteRepository;
import com.example.hospital.repository.UsuarioRepository;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;
import java.util.Locale;

@Transactional
@Controller
@RequestMapping("pacientes")
public class PacienteController {

    @Autowired
    PacienteRepository repository;
    @Autowired
    UsuarioRepository usuarioRepository;
    @Autowired
    AgendamentoRepository agendamentoRepository;

    private List<Usuario> usuariosSemPessoa() {
        return usuarioRepository.findAll().stream()
                .filter(u -> u.getPessoa() == null)
                .toList();
    }

    @GetMapping("/form")
    public ModelAndView form(ModelMap model) {
        model.addAttribute("paciente", new Paciente());
        model.addAttribute("usuarios", usuariosSemPessoa());
        return new ModelAndView("pacientes/form", model);
    }

    @GetMapping("/list")
    public ModelAndView pacientes(@AuthenticationPrincipal UserDetails usuarioLogado,
                                  @RequestParam(required = false) String q,
                                  ModelMap model) {
        Usuario usuario = usuarioRepository.findByLogin(usuarioLogado.getUsername()).orElseThrow();
        boolean administrativo = temPerfil(usuarioLogado, "ADMIN", "SECRETARIA");
        List<Paciente> pacientes;
        if (administrativo) {
            pacientes = repository.findAll();
        } else if (usuario.getPessoa() instanceof Medico medico
                && temPerfil(usuarioLogado, "MEDICO")) {
            pacientes = agendamentoRepository.findPacientesAtendidosOuAgendadosPeloMedico(
                    medico.getId(), StatusAgendamento.CANCELADO);
        } else {
            pacientes = List.of();
        }

        String termo = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        if (!termo.isEmpty()) {
            pacientes = pacientes.stream()
                    .filter(p -> contem(p.getNome(), termo)
                            || contem(p.getCpf(), termo)
                            || contem(p.getTelefone(), termo))
                    .toList();
        }
        model.addAttribute("paciente", pacientes);
        model.addAttribute("usuarios", administrativo ? usuariosSemPessoa() : List.of());
        model.addAttribute("q", q);
        model.addAttribute("administrativo", administrativo);
        return new ModelAndView("pacientes/list", model);
    }

    @PostMapping("/save")
    public ModelAndView salvar(@Valid @ModelAttribute("paciente") Paciente paciente,
                               BindingResult result,
                               @RequestParam(required = false) Long usuarioId,
                               ModelMap model) {
        if (result.hasErrors()) {
            model.addAttribute("usuarios", usuariosSemPessoa());
            return new ModelAndView("pacientes/form", model);
        }

        if (usuarioId != null) {
            Usuario usuario = usuarioRepository.findById(usuarioId).orElseThrow();
            usuario.setPessoa(paciente);      // cascade salva o Paciente
            usuarioRepository.save(usuario);
        } else {
            repository.save(paciente);        // paciente sem login
        }
        return new ModelAndView("redirect:/pacientes/list");
    }

    @PostMapping("/vincular")
    public String vincular(@RequestParam Long pacienteId, @RequestParam Long usuarioId) {
        if (usuarioRepository.existsByPessoaId(pacienteId)) {
            return "redirect:/pacientes/list"; // já tem usuário
        }
        Paciente paciente = repository.findById(pacienteId).orElseThrow();
        Usuario usuario = usuarioRepository.findById(usuarioId).orElseThrow();
        usuario.setPessoa(paciente);
        usuarioRepository.save(usuario);
        return "redirect:/pacientes/list";
    }

    @GetMapping("/edit/{id}")
    public ModelAndView edit(@PathVariable("id") Long id, ModelMap model){
        Paciente paciente = repository.findById(id).orElse(null);
        if (paciente == null) {
            return new ModelAndView("redirect:/pacientes/list");
        }
        model.addAttribute("paciente", paciente);
        model.addAttribute("usuarios", usuariosSemPessoa());
        return new ModelAndView("pacientes/form", model);
    }

    @PostMapping("/remove/{id}")
    public ModelAndView deletar(@PathVariable("id") Long id){
        repository.deleteById(id);
        return new ModelAndView("redirect:/pacientes/list");
    }

    private boolean temPerfil(UserDetails usuario, String... perfis) {
        return usuario.getAuthorities().stream()
                .anyMatch(a -> List.of(perfis).contains(a.getAuthority().replace("ROLE_", "")));
    }

    private boolean contem(String valor, String termo) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(termo);
    }
}
