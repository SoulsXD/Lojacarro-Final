package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.CarroException;
import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.repository.CarroRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarroServiceTest {

    @Mock
    private CarroRepository carroRepository;

    @Mock
    private LogProducerService logService;

    @InjectMocks
    private CarroService carroService;

    private Carro carroValido;

    @BeforeEach
    void setUp() {
        carroValido = new Carro(
                "Toyota", "Corolla", 2023, 2024, "Prata", 12000,
                "FLEX", "AUTOMATICO", 135000.0, "Completo", "DISPONIVEL", "corolla.jpg"
        );
        carroValido.setId(1L);
    }

    @Test
    void cadastrarcarroComSucesso() {
        when(carroRepository.save(any(Carro.class))).thenReturn(carroValido);

        Carro salvo = carroService.save(carroValido, 10L);

        assertNotNull(salvo);
        assertEquals("DISPONIVEL", salvo.getSituacao());
        verify(carroRepository, times(1)).save(any(Carro.class));
    }

    @Test
    void atualizeCarroComSucesso() {
        when(carroRepository.existsById(1L)).thenReturn(true);
        when(carroRepository.save(any(Carro.class))).thenReturn(carroValido);

        carroValido.setPreco(130000.0);
        Carro atualizado = carroService.update(carroValido, 10L);

        assertEquals(130000.0, atualizado.getPreco());
        verify(carroRepository, times(1)).save(carroValido);
    }

    @Test
    void RealizaExclusaoLogicaDoCarro() {
        when(carroRepository.findById(1L)).thenReturn(Optional.of(carroValido));

        carroService.deleteById(1L, 10L);

        assertEquals("INATIVO", carroValido.getSituacao());
        verify(carroRepository, times(1)).save(carroValido);
    }

    @Test
    void validarCamposObrigatoriosEPrecoNegativo() {
        Carro semMarca = new Carro("", "Corolla", 2023, 2024, "Prata", 1000, "FLEX", "AUTO", 100000.0, "", "DISPONIVEL", "a.jpg");
        assertThrows(CarroException.class, () -> carroService.save(semMarca, 1L));

        Carro semModelo = new Carro("Toyota", "", 2023, 2024, "Prata", 1000, "FLEX", "AUTO", 100000.0, "", "DISPONIVEL", "a.jpg");
        assertThrows(CarroException.class, () -> carroService.save(semModelo, 1L));

        Carro semFoto = new Carro("Toyota", "Corolla", 2023, 2024, "Prata", 1000, "FLEX", "AUTO", 100000.0, "", "DISPONIVEL", "");
        assertThrows(CarroException.class, () -> carroService.save(semFoto, 1L));

        Carro precoNegativo = new Carro("Toyota", "Corolla", 2023, 2024, "Prata", 1000, "FLEX", "AUTO", -50.0, "", "DISPONIVEL", "a.jpg");
        assertThrows(CarroException.class, () -> carroService.save(precoNegativo, 1L));
    }

    @Test
    void validarErrosDeIdEBusca() {
        assertThrows(CarroException.class, () -> carroService.deleteById(0L, 1L));
        assertThrows(CarroException.class, () -> carroService.findById(-1L));

        Carro semId = new Carro();
        assertThrows(CarroException.class, () -> carroService.update(semId, 1L));

        when(carroRepository.existsById(99L)).thenReturn(false);
        carroValido.setId(99L);
        assertThrows(CarroException.class, () -> carroService.update(carroValido, 1L));

        when(carroRepository.findById(1L)).thenReturn(Optional.of(carroValido));
        assertTrue(carroService.findById(1L).isPresent());

        when(carroRepository.findAll()).thenReturn(java.util.List.of(carroValido));
        assertEquals(1, carroService.findAll().size());
    }

    @Test
    void validarUploadDeFotografia() {
        when(carroRepository.findById(1L)).thenReturn(Optional.of(carroValido));
        when(carroRepository.save(any(Carro.class))).thenAnswer(inv -> inv.getArgument(0));

        MockMultipartFile arquivoVazio = new MockMultipartFile("file", "vazio.jpg", "image/jpeg", new byte[0]);
        assertThrows(CarroException.class, () -> carroService.salvarFotografia(1L, arquivoVazio, 1L));

        MockMultipartFile tipoInvalido = new MockMultipartFile("file", "doc.pdf", "application/pdf", "abc".getBytes());
        assertThrows(CarroException.class, () -> carroService.salvarFotografia(1L, tipoInvalido, 1L));

        MockMultipartFile imagemValida = new MockMultipartFile("file", "foto.jpg", "image/jpeg", "conteudo".getBytes());
        Carro atualizado = carroService.salvarFotografia(1L, imagemValida, 1L);

        assertNotNull(atualizado.getFotografiaPrincipal());
        assertTrue(atualizado.getFotografiaPrincipal().endsWith("_foto.jpg"));
    }
}