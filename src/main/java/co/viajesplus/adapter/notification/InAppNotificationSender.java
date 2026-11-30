package co.viajesplus.adapter.notification;

import co.viajesplus.application.NotificationSender;
import co.viajesplus.domain.model.Notification;

/** Canal por defecto: el aviso queda visible en la bandeja de avisos del usuario. */
public class InAppNotificationSender implements NotificationSender {

    @Override
    public void send(Notification notification) {
        // La bandeja lee las notificaciones ENVIADA; no hay nada más que transportar.
    }

    @Override
    public String channelName() {
        return "bandeja";
    }
}
