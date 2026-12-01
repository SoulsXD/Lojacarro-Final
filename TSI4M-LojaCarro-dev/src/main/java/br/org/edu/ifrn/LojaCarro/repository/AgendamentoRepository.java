package br.org.edu.ifrn.LojaCarro.repository;

import br.org.edu.ifrn.LojaCarro.model.Agendamento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface AgendamentoRepository extends JpaRepository<Agendamento, Long> {

    @Query("""
            SELECT a FROM Agendamento a
            WHERE a.carro.id = :carroId
              AND a.data = :data
              AND a.situacao = 'CONFIRMADO'
              AND a.horarioInicio < :fim
              AND a.horarioFim > :inicio
            """)
    List<Agendamento> buscarConflitos(
            @Param("carroId") Long carroId,
            @Param("data") LocalDate data,
            @Param("inicio") LocalTime inicio,
            @Param("fim") LocalTime fim
    );

    List<Agendamento> findByCarroIdAndDataAndSituacao(Long carroId, LocalDate data, String situacao);

    List<Agendamento> findByIdClienteOrderByDataDescHorarioInicioDesc(Long idCliente);

    @Query("""
            SELECT a FROM Agendamento a
            WHERE (:data IS NULL OR a.data = :data)
              AND (:carroId IS NULL OR a.carro.id = :carroId)
            ORDER BY a.data DESC, a.horarioInicio ASC
            """)
    List<Agendamento> buscarComFiltros(
            @Param("data") LocalDate data,
            @Param("carroId") Long carroId
    );
}