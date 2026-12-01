package br.org.edu.ifrn.LojaCarro.dto;

import java.time.LocalDate;
import java.time.LocalTime;

public class AgendamentoRequest {

    private Long carroId;
    private String nomeCliente;
    private LocalDate data;
    private LocalTime horarioInicio;

    public AgendamentoRequest() {
    }

    public AgendamentoRequest(Long carroId, String nomeCliente, LocalDate data, LocalTime horarioInicio) {
        this.carroId = carroId;
        this.nomeCliente = nomeCliente;
        this.data = data;
        this.horarioInicio = horarioInicio;
    }

    public Long getCarroId() { return carroId; }
    public void setCarroId(Long carroId) { this.carroId = carroId; }

    public String getNomeCliente() { return nomeCliente; }
    public void setNomeCliente(String nomeCliente) { this.nomeCliente = nomeCliente; }

    public LocalDate getData() { return data; }
    public void setData(LocalDate data) { this.data = data; }

    public LocalTime getHorarioInicio() { return horarioInicio; }
    public void setHorarioInicio(LocalTime horarioInicio) { this.horarioInicio = horarioInicio; }
}