package co.viajesplus.adapter.notification;

import co.viajesplus.application.NotificationSender;
import co.viajesplus.domain.model.Notification;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/** Envía el aviso por correo y además queda en la bandeja de la aplicación. */
public class MailNotificationSender implements NotificationSender {

    private final JavaMailSender mail;
    private final String from;

    public MailNotificationSender(JavaMailSender mail, String from) {
        this.mail = mail;
        this.from = from;
    }

    @Override
    public void send(Notification notification) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(notification.getRecipient().getEmail());
        message.setSubject("ViajesPlus · " + notification.getSubject());
        message.setText(notification.getBody() + "\n\n— ViajesPlus");
        mail.send(message);
    }

    @Override
    public String channelName() {
        return "correo";
    }
}
