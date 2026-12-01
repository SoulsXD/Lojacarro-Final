package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.AgendamentoException;
import br.org.edu.ifrn.LojaCarro.dto.AgendamentoRequest;
import br.org.edu.ifrn.LojaCarro.model.Agendamento;
import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.repository.AgendamentoRepository;
import br.org.edu.ifrn.LojaCarro.repository.CarroRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
public class AgendamentoService {

    public static final LocalTime HORA_ABERTURA = LocalTime.of(8, 0);
    public static final LocalTime HORA_FECHAMENTO = LocalTime.of(18, 0);
    public static final int DURACAO_MINUTOS = 30;

    @Autowired
    private AgendamentoRepository agendamentoRepository;

    @Autowired
    private CarroRepository carroRepository;

    @Autowired
    private LogProducerService logService;

    private void registrarLog(String operacao, Agendamento agendamento, Long idUsuario) {
        try {
            Long idEntidade = (agendamento != null) ? agendamento.getId() : null;
            logService.enviarLog("AGENDAMENTO", operacao, idEntidade, idUsuario);
        } catch (Exception e) {
            System.out.println("Aviso: Falha ao enviar log de agendamento para o RabbitMQ.");
        }
    }

    @Transactional
    public Agendamento agendar(AgendamentoRequest req, Long idUsuario) {
        if (idUsuario == null || idUsuario <= 0) {
            throw new AgendamentoException("Usuário autenticado é obrigatório para agendar.");
        }
        if (req == null || req.getCarroId() == null || req.getData() == null || req.getHorarioInicio() == null) {
            throw new AgendamentoException("Veículo, data e horário são obrigatórios.");
        }
        if (req.getNomeCliente() == null || req.getNomeCliente().trim().isEmpty()) {
            throw new AgendamentoException("Nome do cliente é obrigatório.");
        }

        LocalTime inicio = req.getHorarioInicio();
        LocalTime fim = inicio.plusMinutes(DURACAO_MINUTOS);
        LocalDateTime dataHoraAgendamento = LocalDateTime.of(req.getData(), inicio);

        if (dataHoraAgendamento.isBefore(LocalDateTime.now())) {
            throw new AgendamentoException("Não é permitido agendar em datas ou horários passados.");
        }

        if (inicio.isBefore(HORA_ABERTURA) || fim.isAfter(HORA_FECHAMENTO) || fim.isBefore(inicio)) {
            throw new AgendamentoException("Horário fora do funcionamento da loja (08:00 às 18:00).");
        }

        Carro carro = carroRepository.findByIdForUpdate(req.getCarroId())
                .orElseThrow(() -> new AgendamentoException("Veículo não encontrado."));

        if (!"DISPONIVEL".equalsIgnoreCase(carro.getSituacao())) {
            throw new AgendamentoException("Veículo indisponível para test drive (vendido ou inativo).");
        }

        List<Agendamento> conflitos = agendamentoRepository.buscarConflitos(
                carro.getId(), req.getData(), inicio, fim
        );
        if (!conflitos.isEmpty()) {
            throw new AgendamentoException("Este veículo já possui um agendamento neste horário.");
        }

        Agendamento agendamento = new Agendamento();
        agendamento.setCarro(carro);
        agendamento.setIdCliente(idUsuario);
        agendamento.setNomeCliente(req.getNomeCliente().trim());
        agendamento.setData(req.getData());
        agendamento.setHorarioInicio(inicio);
        agendamento.setHorarioFim(fim);
        agendamento.setSituacao("CONFIRMADO");
        agendamento.setDataHoraCriacao(LocalDateTime.now());

        Agendamento salvo = agendamentoRepository.save(agendamento);
        registrarLog("CRIAR", salvo, idUsuario);
        return salvo;
    }

    public List<String> listarHorariosDisponiveis(Long carroId, LocalDate data) {
        if (carroId == null || data == null) {
            throw new AgendamentoException("Veículo e data são obrigatórios.");
        }
        if (data.isBefore(LocalDate.now())) {
            throw new AgendamentoException("Não há horários disponíveis para datas passadas.");
        }

        Carro carro = carroRepository.findById(carroId)
                .orElseThrow(() -> new AgendamentoException("Veículo não encontrado."));

        if (!"DISPONIVEL".equalsIgnoreCase(carro.getSituacao())) {
            return List.of();
        }

        List<Agendamento> ativos = agendamentoRepository.findByCarroIdAndDataAndSituacao(
                carroId, data, "CONFIRMADO"
        );

        List<String> disponiveis = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("HH:mm");
        LocalDateTime agora = LocalDateTime.now();

        LocalTime slot = HORA_ABERTURA;
        while (!slot.plusMinutes(DURACAO_MINUTOS).isAfter(HORA_FECHAMENTO)) {
            LocalTime slotInicio = slot;
            LocalTime slotFim = slot.plusMinutes(DURACAO_MINUTOS);

            boolean noPassado = LocalDateTime.of(data, slotInicio).isBefore(agora);
            boolean ocupado = ativos.stream().anyMatch(a ->
                    a.getHorarioInicio().isBefore(slotFim) && a.getHorarioFim().isAfter(slotInicio)
            );

            if (!noPassado && !ocupado) {
                disponiveis.add(slotInicio.format(fmt));
            }
            slot = slot.plusMinutes(DURACAO_MINUTOS);
        }

        return disponiveis;
    }

    @Transactional
    public Agendamento cancelar(Long id, Long idUsuario, String cargo) {
        if (idUsuario == null || idUsuario <= 0) {
            throw new AgendamentoException("Usuário autenticado é obrigatório.");
        }

        Agendamento agendamento = agendamentoRepository.findById(id)
                .orElseThrow(() -> new AgendamentoException("Agendamento não encontrado."));

        boolean isStaff = isFuncionario(cargo);
        if (!isStaff && !agendamento.getIdCliente().equals(idUsuario)) {
            throw new AgendamentoException("Você não tem permissão para cancelar o agendamento de outro usuário.");
        }

        if ("CANCELADO".equalsIgnoreCase(agendamento.getSituacao())) {
            throw new AgendamentoException("Este agendamento já está cancelado.");
        }
        if ("REALIZADO".equalsIgnoreCase(agendamento.getSituacao())) {
            throw new AgendamentoException("Não é possível cancelar um agendamento já realizado.");
        }

        LocalDateTime dataHoraAgendamento = LocalDateTime.of(agendamento.getData(), agendamento.getHorarioInicio());
        if (dataHoraAgendamento.isBefore(LocalDateTime.now())) {
            throw new AgendamentoException("Só é permitido cancelar agendamentos futuros.");
        }

        agendamento.setSituacao("CANCELADO");
        Agendamento atualizado = agendamentoRepository.save(agendamento);
        registrarLog("CANCELAR", atualizado, idUsuario);
        return atualizado;
    }

    @Transactional
    public Agendamento marcarRealizado(Long id, Long idUsuario, String cargo) {
        if (!isFuncionario(cargo)) {
            throw new AgendamentoException("Apenas administradores ou vendedores podem marcar como realizado.");
        }

        Agendamento agendamento = agendamentoRepository.findById(id)
                .orElseThrow(() -> new AgendamentoException("Agendamento não encontrado."));

        if ("CANCELADO".equalsIgnoreCase(agendamento.getSituacao())) {
            throw new AgendamentoException("Não é possível marcar um agendamento cancelado como realizado.");
        }

        agendamento.setSituacao("REALIZADO");
        Agendamento atualizado = agendamentoRepository.save(agendamento);
        registrarLog("REALIZAR", atualizado, idUsuario);
        return atualizado;
    }

    public List<Agendamento> listarMeusAgendamentos(Long idUsuario) {
        if (idUsuario == null || idUsuario <= 0) {
            throw new AgendamentoException("Usuário autenticado é obrigatório.");
        }
        return agendamentoRepository.findByIdClienteOrderByDataDescHorarioInicioDesc(idUsuario);
    }

    public List<Agendamento> listarTodos(LocalDate data, Long carroId, String cargo) {
        if (!isFuncionario(cargo)) {
            throw new AgendamentoException("Acesso restrito a administradores e vendedores.");
        }
        return agendamentoRepository.buscarComFiltros(data, carroId);
    }

    private boolean isFuncionario(String cargo) {
        return "ADMINISTRADOR".equalsIgnoreCase(cargo) || "VENDEDOR".equalsIgnoreCase(cargo);
    }
}