package br.org.edu.ifrn.apiusuarios;

import br.org.edu.ifrn.apiusuarios.model.Cargo;
import br.org.edu.ifrn.apiusuarios.model.LogOperacao;
import br.org.edu.ifrn.apiusuarios.model.Usuario;
import br.org.edu.ifrn.apiusuarios.repository.LogOperacaoRepository;
import br.org.edu.ifrn.apiusuarios.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiUsuariosIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private LogOperacaoRepository logRepository;

    private String fazerLoginEObterToken(String email, String senha) throws Exception {
        String response = mockMvc.perform(post("/usuarios/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "senha", senha))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        JsonNode json = objectMapper.readTree(response);
        return json.get("token").asText();
    }

    @Test
    void deveFazerLoginComAdminERejeitarSenhaIncorreta() throws Exception {
        fazerLoginEObterToken("admin@lojacarro.com", "admin123");

        mockMvc.perform(post("/usuarios/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "admin@lojacarro.com", "senha", "errada"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveBloquearEndpointsProtegidosSemAutenticacao() throws Exception {
        mockMvc.perform(get("/usuarios"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/logs"))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveCadastrarListarBuscarEDeletarUsuarioEVerLogs() throws Exception {
        String tokenAdmin = fazerLoginEObterToken("admin@lojacarro.com", "admin123");

        Usuario novo = new Usuario("Maria Teste", "maria@teste.com", "123456", Cargo.CLIENTE);
        String criadoJson = mockMvc.perform(post("/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(novo)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cargo").value("CLIENTE"))
                .andReturn().getResponse().getContentAsString();

        Long idCriado = objectMapper.readTree(criadoJson).get("id").asLong();

        mockMvc.perform(post("/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(novo)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/usuarios")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk());

        mockMvc.perform(get("/usuarios/" + idCriado)
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("maria@teste.com"));

        mockMvc.perform(get("/usuarios/9999")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isNotFound());

        logRepository.save(new LogOperacao(1L, "Teste de log", LocalDateTime.now()));
        mockMvc.perform(get("/logs")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/usuarios/" + idCriado)
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .header("Cargo-Usuario-Logado", "CLIENTE")
                        .header("Id-Usuario-Logado", "2"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/usuarios/" + idCriado)
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .header("Cargo-Usuario-Logado", "ADMINISTRADOR")
                        .header("Id-Usuario-Logado", "1"))
                .andExpect(status().isNoContent());
    }
}