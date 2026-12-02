package com.example.hospital.controller;

import com.example.hospital.model.Perfil;
import com.example.hospital.model.Medico;
import com.example.hospital.model.Pessoa;
import com.example.hospital.model.PessoaFisica;
import com.example.hospital.model.Secretaria;
import com.example.hospital.model.StatusCadastroMedico;
import com.example.hospital.model.Usuario;
import com.example.hospital.repository.PerfilRepository;
import com.example.hospital.repository.UsuarioRepository;
import com.example.hospital.services.CadastroUsuarioService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/usuario")
public class UsuarioController {

    private final UsuarioRepository repository;
    private final PerfilRepository perfilRepository;
    private final CadastroUsuarioService cadastroUsuarioService;

    public UsuarioController(UsuarioRepository repository,
                             PerfilRepository perfilRepository,
                             CadastroUsuarioService cadastroUsuarioService) {
        this.repository = repository;
        this.perfilRepository = perfilRepository;
        this.cadastroUsuarioService = cadastroUsuarioService;
    }

    @GetMapping("/perfis")
    public String telaPerfis(Model model) {
        model.addAttribute("usuarios", repository.findAll());
        model.addAttribute("perfis", perfilRepository.findAll());
        return "usuario/perfis";
    }

    @PostMapping("/{id}/perfil")
    public String associarPerfil(@PathVariable Long id,
                                 @RequestParam Long perfilId,
                                 RedirectAttributes redirect) {
        Usuario u = repository.findById(id).orElseThrow();
        Perfil p = perfilRepository.findById(perfilId).orElseThrow();

        u.getPerfis().clear();
        u.getPerfis().add(p);
        repository.save(u);

        redirect.addFlashAttribute("msg", "Perfil de " + u.getLogin() + " atualizado.");
        return "redirect:/usuario/perfis";
    }

    @GetMapping("/lista")
    public String listar(Model model) {
        model.addAttribute("usuarios", repository.findAll());
        return "usuario/lista";
    }

    @GetMapping("/dados")
    public String dados(@AuthenticationPrincipal UserDetails usuarioLogado, Model model) {
        Usuario usuario = repository.findByLogin(usuarioLogado.getUsername())
                .orElseThrow();
        model.addAttribute("usuario", usuario);
        return "lista";

    }

    @PostMapping("/cadastro")
    public String cadastro(@RequestParam String login,
                           @RequestParam String senha,
                           @RequestParam String tipoCadastro,
                           @RequestParam String nome,
                           @RequestParam String cpf,
                           @RequestParam(required = false) String telefone,
                           @RequestParam(required = false) String crm,
                           @RequestParam(required = false) String especialidade,
                           Model model,
                           RedirectAttributes redirect) {
        model.addAttribute("login", login);
        model.addAttribute("nome", nome);
        model.addAttribute("cpf", cpf);
        model.addAttribute("telefone", telefone);
        model.addAttribute("crm", crm);
        model.addAttribute("especialidade", especialidade);
        model.addAttribute("tipoCadastro", tipoCadastro);
        if (nome.isBlank() || cpf.isBlank()
                || ("PACIENTE".equals(tipoCadastro) && (telefone == null || telefone.isBlank()))
                || ("MEDICO".equals(tipoCadastro)
                && (crm == null || crm.isBlank() || especialidade == null || especialidade.isBlank()))
                || (!List.of("PACIENTE", "MEDICO", "SECRETARIA").contains(tipoCadastro))) {
            model.addAttribute("erro", "Preencha os campos obrigatórios do tipo de cadastro selecionado.");
            return "login/cadastro";
        }

        try {
            if ("PACIENTE".equals(tipoCadastro)) {
                cadastroUsuarioService.cadastrarPaciente(login, senha, nome, cpf, telefone);
                redirect.addFlashAttribute("mensagem", "Cadastro concluído. Você já pode entrar.");
            } else if ("MEDICO".equals(tipoCadastro)) {
                cadastroUsuarioService.solicitarCadastroMedico(login, senha, nome, cpf, crm, especialidade);
                redirect.addFlashAttribute("mensagem",
                        "Solicitação enviada. Seu acesso será liberado após aprovação da administração.");
            } else {
                cadastroUsuarioService.solicitarCadastroSecretaria(login, senha, nome, cpf);
                redirect.addFlashAttribute("mensagem",
                        "Solicitação enviada. Seu acesso será liberado após aprovação da administração.");
            }
            return "redirect:/login";
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("erro", e.getMessage());
            return "login/cadastro";
        }
    }

    @GetMapping({"/cadastros-pendentes", "/medicos-pendentes"})
    public String cadastrosPendentes(Model model) {
        List<SolicitacaoCadastro> solicitacoes = repository
                .findByStatusCadastroMedicoOrderByIdAsc(StatusCadastroMedico.PENDENTE).stream()
                .map(this::paraSolicitacao)
                .toList();
        model.addAttribute("solicitacoes", solicitacoes);
        return "usuario/cadastros-pendentes";
    }

    @PostMapping({"/cadastros-pendentes/{id}/aprovar", "/medicos-pendentes/{id}/aprovar"})
    public String aprovarCadastro(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            String tipo = cadastroUsuarioService.aprovarCadastroProfissional(id);
            redirect.addFlashAttribute("msg", "Cadastro de " + tipo.toLowerCase()
                    + " aprovado; o acesso está liberado.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/usuario/cadastros-pendentes";
    }

    @PostMapping({"/cadastros-pendentes/{id}/rejeitar", "/medicos-pendentes/{id}/rejeitar"})
    public String rejeitarCadastro(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            String tipo = cadastroUsuarioService.rejeitarCadastroProfissional(id);
            redirect.addFlashAttribute("msg", "Solicitação de " + tipo.toLowerCase()
                    + " rejeitada. O acesso permanece bloqueado.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/usuario/cadastros-pendentes";
    }

    private SolicitacaoCadastro paraSolicitacao(Usuario usuario) {
        Pessoa pessoa = usuario.getPessoa();
        if (!(pessoa instanceof PessoaFisica pessoaFisica)) {
            throw new IllegalStateException("A solicitação não possui dados cadastrais válidos.");
        }
        String tipo = pessoa instanceof Secretaria ? "Secretaria" : "Médico";
        String detalhe = pessoa instanceof Medico medico
                ? "CRM " + medico.getCrm() + " · " + medico.getEspecialidade()
                : "Equipe administrativa";
        return new SolicitacaoCadastro(usuario.getId(), usuario.getLogin(),
                pessoaFisica.getNome(), pessoaFisica.getCpf(), tipo, detalhe);
    }

    public record SolicitacaoCadastro(Long id, String login, String nome, String cpf,
                                      String tipo, String detalhe) {
    }
}
