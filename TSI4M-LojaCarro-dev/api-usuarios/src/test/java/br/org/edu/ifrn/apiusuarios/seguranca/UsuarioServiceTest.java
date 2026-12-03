package br.org.edu.ifrn.apiusuarios.seguranca;

import br.org.edu.ifrn.apiusuarios.services.UsuarioService;

import br.org.edu.ifrn.apiusuarios.UsuarioException;
import br.org.edu.ifrn.apiusuarios.model.Cargo;
import br.org.edu.ifrn.apiusuarios.model.Usuario;
import br.org.edu.ifrn.apiusuarios.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository repository;

    @InjectMocks
    private UsuarioService service;

    private Usuario usuario;

    @BeforeEach
    void setUp() {
        usuario = new Usuario("Carlos", "carlos@teste.com", "123456", Cargo.CLIENTE);
        usuario.setId(2L);
    }

    @Test
    void salvarCadastroPublicoComoCliente() {
        usuario.setCargo(Cargo.ADMINISTRADOR);
        when(repository.findByEmail("carlos@teste.com")).thenReturn(Optional.empty());
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario salvo = service.salvar(usuario, null, null);

        assertEquals(Cargo.CLIENTE, salvo.getCargo());
        verify(repository, times(1)).save(usuario);
    }

    @Test
    void validarPermissoesEEmailDuplicadoNoCadastro() {
        assertThrows(UsuarioException.class, () -> service.salvar(usuario, Cargo.CLIENTE, 5L));

        Usuario novoAdmin = new Usuario("Admin", "admin2@teste.com", "123", Cargo.ADMINISTRADOR);
        assertThrows(UsuarioException.class, () -> service.salvar(novoAdmin, Cargo.VENDEDOR, 3L));

        when(repository.findByEmail("carlos@teste.com")).thenReturn(Optional.of(usuario));
        assertThrows(UsuarioException.class, () -> service.salvar(usuario, Cargo.ADMINISTRADOR, 1L));
    }

    @Test
    void listarEBuscarUsuarioPorId() {
        when(repository.findAll()).thenReturn(List.of(usuario));
        assertEquals(1, service.listarTodos().size());

        when(repository.findById(2L)).thenReturn(Optional.of(usuario));
        assertEquals("Carlos", service.buscarPorId(2L).getNome());

        when(repository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(UsuarioException.class, () -> service.buscarPorId(99L));
    }

    @Test
    void deletarUsuarioEValidarRegras() {
        assertThrows(UsuarioException.class, () -> service.deletar(2L, Cargo.CLIENTE, 5L));
        assertThrows(UsuarioException.class, () -> service.deletar(1L, Cargo.ADMINISTRADOR, 1L));

        when(repository.findById(2L)).thenReturn(Optional.of(usuario));
        service.deletar(2L, Cargo.ADMINISTRADOR, 1L);

        verify(repository, times(1)).delete(usuario);
    }

    @Test
    void autenticarUsuarioComSucessoEErros() {
        when(repository.findByEmail("carlos@teste.com")).thenReturn(Optional.of(usuario));
        assertEquals("Carlos", service.autenticar("carlos@teste.com", "123456").getNome());

        assertThrows(UsuarioException.class, () -> service.autenticar("carlos@teste.com", "errada"));

        when(repository.findByEmail("naoexiste@teste.com")).thenReturn(Optional.empty());
        assertThrows(UsuarioException.class, () -> service.autenticar("naoexiste@teste.com", "123456"));
    }
}