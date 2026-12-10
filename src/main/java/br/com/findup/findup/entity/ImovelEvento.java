package br.com.findup.findup.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;

/** Uma mudança detectada num imóvel. O histórico é compartilhado entre os usuários. */
@Entity
@Table(name = "imovel_evento",
        uniqueConstraints = @UniqueConstraint(name = "uk_evento_chave", columnNames = "chave_deduplicacao"),
        indexes = @Index(name = "idx_evento_imovel", columnList = "numero_imovel, detectado_em DESC"))
public class ImovelEvento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "numero_imovel", nullable = false, length = 30)
    private String numeroImovel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoEvento tipo;

    @Column(length = 60)
    private String campo;

    @Column(name = "valor_anterior", length = 500)
    private String valorAnterior;

    @Column(name = "valor_novo", length = 500)
    private String valorNovo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private Prioridade prioridade;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OrigemEvento origem;

    @Column(name = "detectado_em", nullable = false)
    private OffsetDateTime detectadoEm;

    @Column(name = "chave_deduplicacao", nullable = false, length = 200)
    private String chaveDeduplicacao;

    protected ImovelEvento() {
    }

    public ImovelEvento(String numeroImovel, TipoEvento tipo, String campo, String valorAnterior, String valorNovo,
                        OrigemEvento origem, OffsetDateTime detectadoEm, String chaveDeduplicacao) {
        this.numeroImovel = numeroImovel;
        this.tipo = tipo;
        this.campo = campo;
        this.valorAnterior = valorAnterior;
        this.valorNovo = valorNovo;
        this.prioridade = tipo.prioridade();
        this.origem = origem;
        this.detectadoEm = detectadoEm;
        this.chaveDeduplicacao = chaveDeduplicacao;
    }

    public Long getId() { return id; }
    public String getNumeroImovel() { return numeroImovel; }
    public TipoEvento getTipo() { return tipo; }
    public String getCampo() { return campo; }
    public String getValorAnterior() { return valorAnterior; }
    public String getValorNovo() { return valorNovo; }
    public Prioridade getPrioridade() { return prioridade; }
    public OrigemEvento getOrigem() { return origem; }
    public OffsetDateTime getDetectadoEm() { return detectadoEm; }
    public String getChaveDeduplicacao() { return chaveDeduplicacao; }
}
