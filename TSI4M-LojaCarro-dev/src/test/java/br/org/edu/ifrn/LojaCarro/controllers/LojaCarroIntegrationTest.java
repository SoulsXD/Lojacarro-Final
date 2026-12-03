package br.org.edu.ifrn.LojaCarro;

import br.org.edu.ifrn.LojaCarro.dto.AgendamentoRequest;
import br.org.edu.ifrn.LojaCarro.model.Agendamento;
import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.repository.AgendamentoRepository;
import br.org.edu.ifrn.LojaCarro.repository.CarroRepository;
import br.org.edu.ifrn.LojaCarro.services.LogProducerService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LojaCarroIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CarroRepository carroRepository;

    @Autowired
    private AgendamentoRepository agendamentoRepository;

    @MockBean
    private LogProducerService logProducerService;

    private Carro carroSalvo;
    private LocalDate dataFutura;

    @BeforeEach
    void setUp() {
        agendamentoRepository.deleteAll();
        carroRepository.deleteAll();

        carroSalvo = carroRepository.save(new Carro(
                "Chevrolet", "Onix", 2022, 2023, "Branco", 15000,
                "FLEX", "MANUAL", 75000.0, "Econômico", "DISPONIVEL", "onix.jpg"
        ));
        dataFutura = LocalDate.now().plusDays(3);
    }

    @Test
    void deveCadastrarEListarCarroViaEndpoint() throws Exception {
        Carro novo = new Carro(
                "Fiat", "Pulse", 2024, 2024, "Vermelho", 0,
                "FLEX", "AUTOMATICO", 110000.0, "Zero km", "DISPONIVEL", "pulse.jpg"
        );

        mockMvc.perform(post("/carro/salvar")
                        .header("idUsuario", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(novo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marca").value("Fiat"))
                .andExpect(jsonPath("$.situacao").value("DISPONIVEL"));

        mockMvc.perform(get("/carro"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void deveAgendarTestDriveViaEndpoint() throws Exception {
        AgendamentoRequest req = new AgendamentoRequest(
                carroSalvo.getId(), "Ana Paula", dataFutura, LocalTime.of(10, 0)
        );

        mockMvc.perform(post("/agendamento")
                        .header("idUsuario", 20L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.situacao").value("CONFIRMADO"))
                .andExpect(jsonPath("$.nomeCliente").value("Ana Paula"));
    }

    @Test
    void deveImpedirAgendamentoEmHorarioJaOcupado() throws Exception {
        AgendamentoRequest primeiro = new AgendamentoRequest(
                carroSalvo.getId(), "Cliente 1", dataFutura, LocalTime.of(14, 0)
        );
        AgendamentoRequest conflitante = new AgendamentoRequest(
                carroSalvo.getId(), "Cliente 2", dataFutura, LocalTime.of(14, 15)
        );

        mockMvc.perform(post("/agendamento")
                        .header("idUsuario", 21L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(primeiro)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/agendamento")
                        .header("idUsuario", 22L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(conflitante)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("já possui um agendamento")));
    }

    @Test
    void deveCancelarAgendamentoELiberarHorario() throws Exception {
        AgendamentoRequest req = new AgendamentoRequest(
                carroSalvo.getId(), "Lucas", dataFutura, LocalTime.of(15, 0)
        );

        String response = mockMvc.perform(post("/agendamento")
                        .header("idUsuario", 30L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Agendamento criado = objectMapper.readValue(response, Agendamento.class);

        mockMvc.perform(get("/agendamento/disponiveis")
                        .param("carroId", carroSalvo.getId().toString())
                        .param("data", dataFutura.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", not(hasItem("15:00"))));

        mockMvc.perform(put("/agendamento/" + criado.getId() + "/cancelar")
                        .header("idUsuario", 30L)
                        .header("Cargo-Usuario-Logado", "CLIENTE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("CANCELADO"));

        mockMvc.perform(get("/agendamento/disponiveis")
                        .param("carroId", carroSalvo.getId().toString())
                        .param("data", dataFutura.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasItem("15:00")));
    }

    @Test
    void deveBloquearListagemGeralDeAgendamentosParaCliente() throws Exception {
        mockMvc.perform(get("/agendamento")
                        .header("Cargo-Usuario-Logado", "CLIENTE"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Acesso restrito")));
    }

    @Test
    void deveCobrirDemaisEndpointsETratamentoDeErro() throws Exception {
        mockMvc.perform(get("/carro/" + carroSalvo.getId()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/carro/pesquisar")
                        .param("marca", "Chevrolet")
                        .param("modelo", "Onix"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/carro/filtrar")
                        .param("precoMin", "50000")
                        .param("precoMax", "100000")
                        .param("anoFabricacao", "2022"))
                .andExpect(status().isOk());

        carroSalvo.setPreco(72000.0);
        mockMvc.perform(put("/carro/" + carroSalvo.getId())
                        .header("idUsuario", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(carroSalvo)))
                .andExpect(status().isOk());

        Carro invalido = new Carro("", "Onix", 2022, 2023, "Branco", 1000, "FLEX", "MANUAL", 70000.0, "", "DISPONIVEL", "a.jpg");
        mockMvc.perform(post("/carro/salvar")
                        .header("idUsuario", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalido)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(delete("/carro/" + carroSalvo.getId())
                        .header("idUsuario", 1L))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/agendamento/meus")
                        .header("idUsuario", 20L))
                .andExpect(status().isOk());
    }
}