package co.viajesplus.adapter.persistence;

import co.viajesplus.domain.model.Notification;
import co.viajesplus.domain.model.NotificationStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAt(
            NotificationStatus status, Instant now, Pageable pageable);

    List<Notification> findByRecipientIdAndStatusOrderByCreatedAtDesc(Long recipientId, NotificationStatus status);

    long countByRecipientIdAndStatusAndReadAtIsNull(Long recipientId, NotificationStatus status);
}
