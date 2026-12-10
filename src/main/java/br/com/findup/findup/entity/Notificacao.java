package br.com.findup.findup.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;

/** Aviso de um evento para um usuário (sino do topo). Os campos de e-mail ficam prontos para a v2. */
@Entity
@Table(name = "notificacao",
        uniqueConstraints = @UniqueConstraint(name = "uk_notificacao_usuario_evento",
                columnNames = {"email_usuario", "evento_id"}),
        indexes = @Index(name = "idx_notificacao_usuario", columnList = "email_usuario, lida, criada_em DESC"))
public class Notificacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "email_usuario", nullable = false, length = 320)
    private String emailUsuario;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "evento_id", nullable = false)
    private ImovelEvento evento;

    @Column(nullable = false)
    private boolean lida;

    @Column(name = "criada_em", nullable = false)
    private OffsetDateTime criadaEm;

    @Column(name = "enviada_email", nullable = false)
    private boolean enviadaEmail;

    @Column(name = "enviada_email_em")
    private OffsetDateTime enviadaEmailEm;

    protected Notificacao() {
    }

    public Notificacao(String emailUsuario, ImovelEvento evento, OffsetDateTime criadaEm) {
        this.emailUsuario = emailUsuario;
        this.evento = evento;
        this.criadaEm = criadaEm;
    }

    public Long getId() { return id; }
    public String getEmailUsuario() { return emailUsuario; }
    public ImovelEvento getEvento() { return evento; }
    public boolean isLida() { return lida; }
    public void marcarLida() { this.lida = true; }
    public OffsetDateTime getCriadaEm() { return criadaEm; }
    public boolean isEnviadaEmail() { return enviadaEmail; }
    public OffsetDateTime getEnviadaEmailEm() { return enviadaEmailEm; }
}
