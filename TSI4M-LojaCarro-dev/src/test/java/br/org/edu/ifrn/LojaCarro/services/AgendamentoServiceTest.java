package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.AgendamentoException;
import br.org.edu.ifrn.LojaCarro.dto.AgendamentoRequest;
import br.org.edu.ifrn.LojaCarro.model.Agendamento;
import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.repository.AgendamentoRepository;
import br.org.edu.ifrn.LojaCarro.repository.CarroRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AgendamentoServiceTest {

    @Mock
    private AgendamentoRepository agendamentoRepository;

    @Mock
    private CarroRepository carroRepository;

    @Mock
    private LogProducerService logService;

    @InjectMocks
    private AgendamentoService agendamentoService;

    private Carro carroDisponivel;
    private LocalDate dataFutura;

    @BeforeEach
    void setUp() {
        carroDisponivel = new Carro(
                "Honda", "Civic", 2022, 2023, "Preto", 20000,
                "FLEX", "AUTOMATICO", 125000.0, "Conservado", "DISPONIVEL", "civic.jpg"
        );
        carroDisponivel.setId(1L);
        dataFutura = LocalDate.now().plusDays(2);
    }

    @Test
    void AgendarTestDriveComSucesso() {
        AgendamentoRequest req = new AgendamentoRequest(1L, "João Silva", dataFutura, LocalTime.of(14, 0));

        when(carroRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(carroDisponivel));
        when(agendamentoRepository.buscarConflitos(1L, dataFutura, LocalTime.of(14, 0), LocalTime.of(14, 30)))
                .thenReturn(List.of());
        when(agendamentoRepository.save(any(Agendamento.class))).thenAnswer(inv -> inv.getArgument(0));

        Agendamento salvo = agendamentoService.agendar(req, 5L);

        assertEquals("CONFIRMADO", salvo.getSituacao());
        assertEquals(LocalTime.of(14, 30), salvo.getHorarioFim());
        verify(agendamentoRepository, times(1)).save(any(Agendamento.class));
    }

    @Test
    void ImpedirAgendamentoEmHorarioOcupado() {
        AgendamentoRequest req = new AgendamentoRequest(1L, "Maria Souza", dataFutura, LocalTime.of(14, 15));

        when(carroRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(carroDisponivel));
        when(agendamentoRepository.buscarConflitos(1L, dataFutura, LocalTime.of(14, 15), LocalTime.of(14, 45)))
                .thenReturn(List.of(new Agendamento()));

        AgendamentoException ex = assertThrows(AgendamentoException.class, () -> agendamentoService.agendar(req, 6L));

        assertEquals("Este veículo já possui um agendamento neste horário.", ex.getMessage());
        verify(agendamentoRepository, never()).save(any());
    }

    @Test
    void ImpedirAgendamentoDeVeiculoIndisponivel() {
        carroDisponivel.setSituacao("VENDIDO");
        AgendamentoRequest req = new AgendamentoRequest(1L, "Carlos", dataFutura, LocalTime.of(10, 0));

        when(carroRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(carroDisponivel));

        AgendamentoException ex = assertThrows(AgendamentoException.class, () -> agendamentoService.agendar(req, 7L));

        assertTrue(ex.getMessage().contains("indisponível"));
    }

    @Test
    void cancelarAgendamentoFuturoComSucesso() {
        Agendamento agendamento = new Agendamento();
        agendamento.setId(99L);
        agendamento.setIdCliente(5L);
        agendamento.setData(dataFutura);
        agendamento.setHorarioInicio(LocalTime.of(15, 0));
        agendamento.setSituacao("CONFIRMADO");

        when(agendamentoRepository.findById(99L)).thenReturn(Optional.of(agendamento));
        when(agendamentoRepository.save(any(Agendamento.class))).thenAnswer(inv -> inv.getArgument(0));

        Agendamento cancelado = agendamentoService.cancelar(99L, 5L, "CLIENTE");

        assertEquals("CANCELADO", cancelado.getSituacao());
    }

    @Test
    void IimpedirClienteDeListarTodosAgendamentos() {
        AgendamentoException ex = assertThrows(
                AgendamentoException.class,
                () -> agendamentoService.listarTodos(null, null, "CLIENTE")
        );

        assertTrue(ex.getMessage().contains("Acesso restrito"));
    }
}