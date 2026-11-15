package br.com.findup.findup.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "imoveis")
public class Imovel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Identificador original fornecido pela Caixa. Mantido como String.
    @Column(length = 30)
    private String codigoCaixa;

    @Column(length = 2)
    private String estado;

    @Column(length = 150)
    private String cidade;

    @Column(length = 200)
    private String bairro;

    @Column(length = 500)
    private String endereco;

    @Column(precision = 15, scale = 2)
    private BigDecimal valorVenda;

    @Column(precision = 15, scale = 2)
    private BigDecimal valorAvaliacao;

    // Percentual informado pela Caixa, por exemplo 69.01.
    @Column(precision = 5, scale = 2)
    private BigDecimal desconto;

    // Boolean permite null quando a informação não estiver disponível.
    private Boolean financiamento;

    @Column(length = 100)
    private String modalidade;

    @Column(length = 100)
    private String tipoImovel;

    @Column(precision = 12, scale = 2)
    private BigDecimal areaTotal;

    @Column(precision = 12, scale = 2)
    private BigDecimal areaPrivativa;

    @Column(precision = 12, scale = 2)
    private BigDecimal areaTerreno;

    private Integer quartos;

    private Integer vagas;

    @Column(columnDefinition = "text")
    private String descricao;

    @Column(length = 1000)
    private String linkCaixa;

    public Imovel() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCodigoCaixa() {
        return codigoCaixa;
    }

    public void setCodigoCaixa(String codigoCaixa) {
        this.codigoCaixa = codigoCaixa;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public String getCidade() {
        return cidade;
    }

    public void setCidade(String cidade) {
        this.cidade = cidade;
    }

    public String getBairro() {
        return bairro;
    }

    public void setBairro(String bairro) {
        this.bairro = bairro;
    }

    public String getEndereco() {
        return endereco;
    }

    public void setEndereco(String endereco) {
        this.endereco = endereco;
    }

    public BigDecimal getValorVenda() {
        return valorVenda;
    }

    public void setValorVenda(BigDecimal valorVenda) {
        this.valorVenda = valorVenda;
    }

    public BigDecimal getValorAvaliacao() {
        return valorAvaliacao;
    }

    public void setValorAvaliacao(BigDecimal valorAvaliacao) {
        this.valorAvaliacao = valorAvaliacao;
    }

    public BigDecimal getDesconto() {
        return desconto;
    }

    public void setDesconto(BigDecimal desconto) {
        this.desconto = desconto;
    }

    public Boolean getFinanciamento() {
        return financiamento;
    }

    public void setFinanciamento(Boolean financiamento) {
        this.financiamento = financiamento;
    }

    public String getModalidade() {
        return modalidade;
    }

    public void setModalidade(String modalidade) {
        this.modalidade = modalidade;
    }

    public String getTipoImovel() {
        return tipoImovel;
    }

    public void setTipoImovel(String tipoImovel) {
        this.tipoImovel = tipoImovel;
    }

    public BigDecimal getAreaTotal() {
        return areaTotal;
    }

    public void setAreaTotal(BigDecimal areaTotal) {
        this.areaTotal = areaTotal;
    }

    public BigDecimal getAreaPrivativa() {
        return areaPrivativa;
    }

    public void setAreaPrivativa(BigDecimal areaPrivativa) {
        this.areaPrivativa = areaPrivativa;
    }

    public BigDecimal getAreaTerreno() {
        return areaTerreno;
    }

    public void setAreaTerreno(BigDecimal areaTerreno) {
        this.areaTerreno = areaTerreno;
    }

    public Integer getQuartos() {
        return quartos;
    }

    public void setQuartos(Integer quartos) {
        this.quartos = quartos;
    }

    public Integer getVagas() {
        return vagas;
    }

    public void setVagas(Integer vagas) {
        this.vagas = vagas;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public String getLinkCaixa() {
        return linkCaixa;
    }

    public void setLinkCaixa(String linkCaixa) {
        this.linkCaixa = linkCaixa;
    }
}
