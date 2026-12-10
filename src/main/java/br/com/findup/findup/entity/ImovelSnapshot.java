package br.com.findup.findup.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;

/**
 * Último estado observado de um imóvel com pelo menos uma estrela.
 * A parte do CSV e a parte do anúncio são atualizadas por jobs diferentes; cada parte
 * só é comparada depois de ter sido observada uma vez (origemCsvData / paginaConsultadaEm preenchidos).
 */
@Entity
@Table(name = "imovel_snapshot")
public class ImovelSnapshot {

    @Id
    @Column(name = "numero_imovel", length = 30)
    private String numeroImovel;

    /** false quando o imóvel não estava na última publicação válida; null antes da primeira observação. */
    @Column(name = "na_publicacao")
    private Boolean naPublicacao;

    @Column(precision = 15, scale = 2)
    private BigDecimal preco;

    @Column(name = "valor_avaliacao", precision = 15, scale = 2)
    private BigDecimal valorAvaliacao;

    private String modalidade;

    private String financiamento;

    @Column(length = 500)
    private String endereco;

    @Column(name = "origem_csv_data")
    private LocalDate origemCsvData;

    /** DISPONIVEL, ENCERRADA ou RETIRADO. */
    @Column(name = "situacao_pagina", length = 20)
    private String situacaoPagina;

    /** Fim do relógio da Venda Online ou data do próximo leilão (horário de Brasília). */
    @Column(name = "data_evento")
    private LocalDateTime dataEvento;

    /** Menor marco de prazo (48, 24 ou 2 horas) já cruzado para a dataEvento atual. */
    @Column(name = "marco_prazo")
    private Integer marcoPrazo;

    private Integer lances;

    @Column(name = "ultimo_lance", precision = 15, scale = 2)
    private BigDecimal ultimoLance;

    @Column(length = 30)
    private String despesas;

    @Column(name = "pagina_consultada_em")
    private OffsetDateTime paginaConsultadaEm;

    protected ImovelSnapshot() {
    }

    public ImovelSnapshot(String numeroImovel) {
        this.numeroImovel = numeroImovel;
    }

    public String getNumeroImovel() { return numeroImovel; }

    public Boolean getNaPublicacao() { return naPublicacao; }
    public void setNaPublicacao(Boolean naPublicacao) { this.naPublicacao = naPublicacao; }

    public BigDecimal getPreco() { return preco; }
    public void setPreco(BigDecimal preco) { this.preco = preco; }

    public BigDecimal getValorAvaliacao() { return valorAvaliacao; }
    public void setValorAvaliacao(BigDecimal valorAvaliacao) { this.valorAvaliacao = valorAvaliacao; }

    public String getModalidade() { return modalidade; }
    public void setModalidade(String modalidade) { this.modalidade = modalidade; }

    public String getFinanciamento() { return financiamento; }
    public void setFinanciamento(String financiamento) { this.financiamento = financiamento; }

    public String getEndereco() { return endereco; }
    public void setEndereco(String endereco) { this.endereco = endereco; }

    public LocalDate getOrigemCsvData() { return origemCsvData; }
    public void setOrigemCsvData(LocalDate origemCsvData) { this.origemCsvData = origemCsvData; }

    public String getSituacaoPagina() { return situacaoPagina; }
    public void setSituacaoPagina(String situacaoPagina) { this.situacaoPagina = situacaoPagina; }

    public LocalDateTime getDataEvento() { return dataEvento; }
    public void setDataEvento(LocalDateTime dataEvento) { this.dataEvento = dataEvento; }

    public Integer getMarcoPrazo() { return marcoPrazo; }
    public void setMarcoPrazo(Integer marcoPrazo) { this.marcoPrazo = marcoPrazo; }

    public Integer getLances() { return lances; }
    public void setLances(Integer lances) { this.lances = lances; }

    public BigDecimal getUltimoLance() { return ultimoLance; }
    public void setUltimoLance(BigDecimal ultimoLance) { this.ultimoLance = ultimoLance; }

    public String getDespesas() { return despesas; }
    public void setDespesas(String despesas) { this.despesas = despesas; }

    public OffsetDateTime getPaginaConsultadaEm() { return paginaConsultadaEm; }
    public void setPaginaConsultadaEm(OffsetDateTime paginaConsultadaEm) { this.paginaConsultadaEm = paginaConsultadaEm; }
}
