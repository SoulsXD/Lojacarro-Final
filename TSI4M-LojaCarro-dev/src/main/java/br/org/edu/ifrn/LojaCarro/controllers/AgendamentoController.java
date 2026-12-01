package br.org.edu.ifrn.LojaCarro.controllers;

import br.org.edu.ifrn.LojaCarro.AgendamentoException;
import br.org.edu.ifrn.LojaCarro.dto.AgendamentoRequest;
import br.org.edu.ifrn.LojaCarro.model.Agendamento;
import br.org.edu.ifrn.LojaCarro.services.AgendamentoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@CrossOrigin(origins = "*")
@RestController
@RequestMapping("/agendamento")
public class AgendamentoController {

    @Autowired
    private AgendamentoService agendamentoService;

    @PostMapping
    public ResponseEntity<Agendamento> criar(
            @RequestBody AgendamentoRequest request,
            @RequestHeader(value = "idUsuario", required = false) Long idUsuario) {
        Agendamento salvo = agendamentoService.agendar(request, idUsuario);
        return ResponseEntity.status(HttpStatus.CREATED).body(salvo);
    }

    @GetMapping("/disponiveis")
    public ResponseEntity<List<String>> horariosDisponiveis(
            @RequestParam Long carroId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return ResponseEntity.ok(agendamentoService.listarHorariosDisponiveis(carroId, data));
    }

    @GetMapping("/meus")
    public ResponseEntity<List<Agendamento>> meusAgendamentos(
            @RequestHeader(value = "idUsuario", required = false) Long idUsuario) {
        return ResponseEntity.ok(agendamentoService.listarMeusAgendamentos(idUsuario));
    }

    @GetMapping
    public ResponseEntity<List<Agendamento>> listarTodos(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @RequestParam(required = false) Long carroId,
            @RequestHeader(value = "Cargo-Usuario-Logado", required = false) String cargo) {
        return ResponseEntity.ok(agendamentoService.listarTodos(data, carroId, cargo));
    }

    @PutMapping("/{id}/cancelar")
    public ResponseEntity<Agendamento> cancelar(
            @PathVariable Long id,
            @RequestHeader(value = "idUsuario", required = false) Long idUsuario,
            @RequestHeader(value = "Cargo-Usuario-Logado", required = false) String cargo) {
        return ResponseEntity.ok(agendamentoService.cancelar(id, idUsuario, cargo));
    }

    @PutMapping("/{id}/realizar")
    public ResponseEntity<Agendamento> marcarRealizado(
            @PathVariable Long id,
            @RequestHeader(value = "idUsuario", required = false) Long idUsuario,
            @RequestHeader(value = "Cargo-Usuario-Logado", required = false) String cargo) {
        return ResponseEntity.ok(agendamentoService.marcarRealizado(id, idUsuario, cargo));
    }

    @ExceptionHandler(AgendamentoException.class)
    public ResponseEntity<String> tratarErroAgendamento(AgendamentoException ex) {
        return ResponseEntity.badRequest().body(ex.getMessage());
    }
}