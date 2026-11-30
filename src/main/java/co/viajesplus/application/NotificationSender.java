package co.viajesplus.application;

import co.viajesplus.domain.model.Notification;

/** Puerto de salida: canal por el que se entrega un aviso (bandeja en la app o correo). */
public interface NotificationSender {

    void send(Notification notification) throws Exception;

    String channelName();
}
