package com.example.hospital.controller;

import com.example.hospital.model.Medico;
import com.example.hospital.model.ValorConsultaMedico;
import com.example.hospital.repository.MedicoRepository;
import com.example.hospital.repository.ValorConsultaMedicoRepository;
import com.example.hospital.services.ValorConsultaService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/valores-consulta")
public class ValorConsultaController {

    private final MedicoRepository medicoRepository;
    private final ValorConsultaMedicoRepository valorRepository;
    private final ValorConsultaService valorService;

    public ValorConsultaController(MedicoRepository medicoRepository,
                                   ValorConsultaMedicoRepository valorRepository,
                                   ValorConsultaService valorService) {
        this.medicoRepository = medicoRepository;
        this.valorRepository = valorRepository;
        this.valorService = valorService;
    }

    @GetMapping
    public ModelAndView listar(ModelMap model) {
        List<ValorConsultaMedico> valores = valorRepository.findAllByOrderByMedicoNomeAscVigenteDesdeDesc();
        Map<Long, List<ValorConsultaMedico>> porMedico = new LinkedHashMap<>();
        Map<Long, Medico> medicos = new LinkedHashMap<>();
        for (ValorConsultaMedico valor : valores) {
            Long medicoId = valor.getMedico().getId();
            medicos.putIfAbsent(medicoId, valor.getMedico());
            porMedico.computeIfAbsent(medicoId, ignorado -> new ArrayList<>()).add(valor);
        }

        List<HistoricoMedico> historicos = porMedico.entrySet().stream()
                .map(entrada -> new HistoricoMedico(
                        medicos.get(entrada.getKey()), List.copyOf(entrada.getValue())))
                .toList();
        model.addAttribute("medicos", medicoRepository.findAll());
        model.addAttribute("historicos", historicos);
        model.addAttribute("dataMinima", LocalDate.now());
        return new ModelAndView("valores-consulta/list", model);
    }

    @PostMapping
    public ModelAndView registrar(@RequestParam Long medicoId,
                                  @RequestParam BigDecimal valor,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate vigenteDesde,
                                  RedirectAttributes attributes) {
        try {
            valorService.registrarNovaVigencia(medicoId, valor, vigenteDesde);
            attributes.addFlashAttribute("mensagem",
                    "Nova vigência registrada. As consultas anteriores mantêm seus valores originais.");
        } catch (IllegalArgumentException e) {
            attributes.addFlashAttribute("erro", e.getMessage());
        }
        return new ModelAndView("redirect:/valores-consulta");
    }

    public record HistoricoMedico(Medico medico, List<ValorConsultaMedico> valores) {
    }
}
