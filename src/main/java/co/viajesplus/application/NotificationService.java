package co.viajesplus.application;

import co.viajesplus.adapter.persistence.NotificationRepository;
import co.viajesplus.domain.model.AppUser;
import co.viajesplus.domain.model.Notification;
import co.viajesplus.domain.model.NotificationStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/**
 * T012 · NFR-VIA-003 · ADR-004. Patrón outbox: el aviso se guarda en la misma transacción
 * que la decisión y un despachador lo entrega cada pocos segundos, reintentando si falla.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notifications;
    private final NotificationSender sender;
    private final Clock clock;
    private final int maxAttempts;

    public NotificationService(NotificationRepository notifications, NotificationSender sender, Clock clock,
                               @Value("${viajesplus.notifications.max-attempts:5}") int maxAttempts) {
        this.notifications = notifications;
        this.sender = sender;
        this.clock = clock;
        this.maxAttempts = maxAttempts;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(AppUser recipient, String subject, String body) {
        if (recipient != null) {
            notifications.save(new Notification(recipient, subject, body, clock.instant()));
        }
    }

    @Scheduled(fixedDelayString = "${viajesplus.notifications.dispatch-interval-ms:2000}")
    @Transactional
    public int dispatchPending() {
        List<Notification> due = notifications.findByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAt(
                NotificationStatus.PENDIENTE, clock.instant(), PageRequest.of(0, 50));
        for (Notification n : due) {
            try {
                sender.send(n);
                n.markSent(clock.instant());
            } catch (Exception e) {
                n.markFailed(e.getClass().getSimpleName(), maxAttempts, clock.instant());
                // Solo id y estado: el log no lleva destinatario ni contenido (Ley 1581)
                log.warn("Aviso {} no entregado por {} (intento {})", n.getId(), sender.channelName(), n.getAttempts());
            }
        }
        return due.size();
    }

    @Transactional(readOnly = true)
    public List<Notification> inbox(AppUser user) {
        return notifications.findByRecipientIdAndStatusOrderByCreatedAtDesc(user.getId(), NotificationStatus.ENVIADA);
    }

    @Transactional(readOnly = true)
    public long unreadCount(AppUser user) {
        return notifications.countByRecipientIdAndStatusAndReadAtIsNull(user.getId(), NotificationStatus.ENVIADA);
    }

    @Transactional
    public void markAllRead(AppUser user) {
        notifications.findByRecipientIdAndStatusOrderByCreatedAtDesc(user.getId(), NotificationStatus.ENVIADA)
                .forEach(n -> n.markRead(clock.instant()));
    }
}
