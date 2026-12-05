package cl.transaccion.model;

import cl.transaccion.dto.TransaccionDto;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "transacciones",
    uniqueConstraints = @UniqueConstraint(columnNames = {"owner_id", "request_key"}))
public class TransaccionEntity {
  @Id private UUID id;

  @Column(name = "owner_id", nullable = false, length = 200)
  private String ownerId;

  @Column(name = "request_key", nullable = false, length = 100)
  private String requestKey;

  @Column(nullable = false, length = 100)
  private String usuario;

  @Column(nullable = false, precision = 14, scale = 2)
  private BigDecimal monto;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 12)
  private Origen origen;

  @Column(nullable = false)
  private Instant createdAt;

  @Column(nullable = false)
  private boolean kafkaPublished;

  @Column(nullable = false)
  private boolean rabbitPublished;

  @Column(nullable = false)
  private boolean kafkaConsumed;

  @Column(nullable = false)
  private boolean rabbitConsumed;

  @Column(nullable = false)
  private int attempts;

  @Column(nullable = false)
  private Instant nextAttemptAt;

  @Column(length = 160)
  private String lastError;

  @Version private long version;

  protected TransaccionEntity() {}

  public TransaccionEntity(String owner, String key, TransaccionDto dto) {
    id = UUID.randomUUID();
    ownerId = owner;
    requestKey = key;
    usuario = dto.usuario();
    monto = dto.monto();
    origen = dto.origen();
    createdAt = Instant.now();
    nextAttemptAt = createdAt;
  }

  public boolean same(TransaccionDto dto) {
    return usuario.equals(dto.usuario())
        && monto.compareTo(dto.monto()) == 0
        && origen == dto.origen();
  }

  public TransaccionEvent event() {
    return new TransaccionEvent(id, usuario, monto, origen, createdAt.toEpochMilli());
  }

  public UUID getId() {
    return id;
  }

  public String getOwnerId() {
    return ownerId;
  }

  public String getUsuario() {
    return usuario;
  }

  public BigDecimal getMonto() {
    return monto;
  }

  public Origen getOrigen() {
    return origen;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public boolean isKafkaPublished() {
    return kafkaPublished;
  }

  public boolean isRabbitPublished() {
    return rabbitPublished;
  }

  public boolean isKafkaConsumed() {
    return kafkaConsumed;
  }

  public boolean isRabbitConsumed() {
    return rabbitConsumed;
  }

  public int getAttempts() {
    return attempts;
  }

  public String getLastError() {
    return lastError;
  }

  public void published(boolean kafka) {
    if (kafka) kafkaPublished = true;
    else rabbitPublished = true;
  }

  public void consumed(boolean kafka) {
    if (kafka) kafkaConsumed = true;
    else rabbitConsumed = true;
  }

  public void failed(String code) {
    attempts++;
    lastError = code;
    nextAttemptAt = Instant.now().plusSeconds(Math.min(60, 1L << Math.min(attempts, 6)));
  }

  public void delivered() {
    lastError = null;
  }
}
