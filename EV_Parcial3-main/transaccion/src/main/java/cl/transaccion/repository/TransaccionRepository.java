package cl.transaccion.repository;

import cl.transaccion.model.TransaccionEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface TransaccionRepository extends JpaRepository<TransaccionEntity, UUID> {
  Optional<TransaccionEntity> findByOwnerIdAndRequestKey(String ownerId, String requestKey);

  Page<TransaccionEntity> findByOwnerId(String ownerId, Pageable pageable);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select t from TransaccionEntity t where t.id=:id")
  Optional<TransaccionEntity> lock(@Param("id") UUID id);

  @Query(
      "select t.id from TransaccionEntity t where (t.kafkaPublished=false or"
          + " t.rabbitPublished=false) and t.nextAttemptAt<=:now order by t.createdAt")
  List<UUID> pending(@Param("now") Instant now, Pageable pageable);
}
