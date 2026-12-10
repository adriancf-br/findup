package br.com.findup.findup.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Uma publicação diária da Caixa já vista pelo FindUp, válida ou não para comparação. */
@Entity
@Table(name = "publicacao_csv")
public class PublicacaoCsv {

    @Id
    @Column(name = "data_geracao")
    private LocalDate dataGeracao;

    @Column(name = "total_imoveis", nullable = false)
    private Integer totalImoveis;

    @Column(nullable = false)
    private Boolean valida;

    @Column(name = "registrada_em", nullable = false)
    private OffsetDateTime registradaEm;

    protected PublicacaoCsv() {
    }

    public PublicacaoCsv(LocalDate dataGeracao, int totalImoveis, boolean valida, OffsetDateTime registradaEm) {
        this.dataGeracao = dataGeracao;
        this.totalImoveis = totalImoveis;
        this.valida = valida;
        this.registradaEm = registradaEm;
    }

    public LocalDate getDataGeracao() { return dataGeracao; }
    public int getTotalImoveis() { return totalImoveis; }
    public boolean isValida() { return valida; }
    public OffsetDateTime getRegistradaEm() { return registradaEm; }
}
