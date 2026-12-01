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
    void LancaExcecaoQuandoDadosObrigatoriosForemInvalidos() {
        carroValido.setMarca("   ");

        CarroException ex = assertThrows(CarroException.class, () -> carroService.save(carroValido, 10L));

        assertEquals("A marca do carro é obrigatória.", ex.getMessage());
        verify(carroRepository, never()).save(any());
    }

    @Test
    void RealizaExclusaoLogicaDoCarro() {
        when(carroRepository.findById(1L)).thenReturn(Optional.of(carroValido));

        carroService.deleteById(1L, 10L);

        assertEquals("INATIVO", carroValido.getSituacao());
        verify(carroRepository, times(1)).save(carroValido);
    }
}