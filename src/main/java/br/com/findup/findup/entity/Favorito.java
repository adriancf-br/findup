package br.com.findup.findup.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Imóvel que um usuário conectado escolheu acompanhar. */
@Entity
@Table(name = "favoritos",
        uniqueConstraints = @UniqueConstraint(name = "uk_favorito_usuario_imovel",
                columnNames = {"email_usuario", "numero_imovel"}),
        indexes = @Index(name = "idx_favorito_usuario", columnList = "email_usuario"))
public class Favorito {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "email_usuario", nullable = false, length = 320)
    private String emailUsuario;

    /** Número do imóvel sem pontuação. */
    @Column(name = "numero_imovel", nullable = false, length = 30)
    private String numeroImovel;

    @Column(length = 2)
    private String uf;

    private String cidade;

    private String bairro;

    /** Preço na lista da Caixa no momento em que o imóvel foi favoritado. */
    @Column(name = "preco_ao_favoritar", precision = 15, scale = 2)
    private BigDecimal precoAoFavoritar;

    @Column(name = "modalidade_ao_favoritar")
    private String modalidadeAoFavoritar;

    @Column(name = "criado_em", nullable = false)
    private OffsetDateTime criadoEm;

    /** Nível do "sino": o que gera notificação para este usuário. */
    @Enumerated(EnumType.STRING)
    @Column(name = "nivel_alerta", nullable = false, length = 10)
    private NivelAlerta nivelAlerta = NivelAlerta.URGENTES;

    public Favorito() {
    }

    public Long getId() { return id; }

    public String getEmailUsuario() { return emailUsuario; }
    public void setEmailUsuario(String emailUsuario) { this.emailUsuario = emailUsuario; }

    public String getNumeroImovel() { return numeroImovel; }
    public void setNumeroImovel(String numeroImovel) { this.numeroImovel = numeroImovel; }

    public String getUf() { return uf; }
    public void setUf(String uf) { this.uf = uf; }

    public String getCidade() { return cidade; }
    public void setCidade(String cidade) { this.cidade = cidade; }

    public String getBairro() { return bairro; }
    public void setBairro(String bairro) { this.bairro = bairro; }

    public BigDecimal getPrecoAoFavoritar() { return precoAoFavoritar; }
    public void setPrecoAoFavoritar(BigDecimal precoAoFavoritar) { this.precoAoFavoritar = precoAoFavoritar; }

    public String getModalidadeAoFavoritar() { return modalidadeAoFavoritar; }
    public void setModalidadeAoFavoritar(String modalidadeAoFavoritar) { this.modalidadeAoFavoritar = modalidadeAoFavoritar; }

    public OffsetDateTime getCriadoEm() { return criadoEm; }
    public void setCriadoEm(OffsetDateTime criadoEm) { this.criadoEm = criadoEm; }

    public NivelAlerta getNivelAlerta() { return nivelAlerta; }
    public void setNivelAlerta(NivelAlerta nivelAlerta) { this.nivelAlerta = nivelAlerta; }
}
