package br.org.edu.ifrn.apiusuarios.seguranca;

import br.org.edu.ifrn.apiusuarios.model.Cargo;
import br.org.edu.ifrn.apiusuarios.model.Usuario;
import com.auth0.jwt.JWT;
import com.auth0.jwt.interfaces.DecodedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class TokenServiceTest {

    private TokenService tokenService;

    @BeforeEach
    void setUp() {
        tokenService = new TokenService();
        ReflectionTestUtils.setField(tokenService, "secret", "segredo-teste-jwt-123");
    }

    @Test
    void ValidarTokenJwtCorreta() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setNome("João Silva");
        usuario.setEmail("joao@teste.com");
        usuario.setCargo(Cargo.CLIENTE);

        String token = tokenService.gerarToken(usuario);

        assertNotNull(token);
        assertFalse(token.isBlank());
        assertEquals("joao@teste.com", tokenService.validarToken(token));

        DecodedJWT decoded = JWT.decode(token);
        assertEquals("João Silva", decoded.getClaim("nome").asString());
        assertEquals("CLIENTE", decoded.getClaim("cargo").asString());
        assertEquals(1L, decoded.getClaim("id").asLong());
    }

    @Test
    void retornaVazioParaInvalido() {
        String subject = tokenService.validarToken("token.invalido.qualquer");

        assertEquals("", subject);
    }

    @Test
    void rejeitarTokenAssinadoComSegredoDiferente() {
        Usuario usuario = new Usuario();
        usuario.setId(2L);
        usuario.setNome("Admin");
        usuario.setEmail("admin@teste.com");
        usuario.setCargo(Cargo.ADMINISTRADOR);

        String token = tokenService.gerarToken(usuario);

        TokenService outroTokenService = new TokenService();
        ReflectionTestUtils.setField(outroTokenService, "secret", "segredo-diferente");

        assertEquals("", outroTokenService.validarToken(token));
    }
}