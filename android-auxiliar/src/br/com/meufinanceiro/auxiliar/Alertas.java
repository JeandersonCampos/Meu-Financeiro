package br.com.meufinanceiro.auxiliar;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.service.notification.*;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Collections;

public final class Alertas extends NotificationListenerService {
    private static final String CANAL = "sugestoes";

    @Override public void onNotificationPosted(StatusBarNotification alerta) {
        SharedPreferences prefs = getSharedPreferences(Configuracoes.PREFS, MODE_PRIVATE);
        if (!prefs.getStringSet(Configuracoes.BANCOS, Collections.emptySet()).contains(alerta.getPackageName())) return;
        Notification original = alerta.getNotification();
        if ((original.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        Bundle dados = original.extras;
        if (dados == null) return;
        CharSequence texto = dados.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (texto == null) texto = dados.getCharSequence(Notification.EXTRA_TEXT, "");
        Transacao transacao = Transacao.ler(dados.getCharSequence(Notification.EXTRA_TITLE, "") + " " + texto);
        if (transacao == null) return;

        Uri app = Uri.parse(prefs.getString(Configuracoes.URL, ""));
        if (!Configuracoes.enderecoValido(app)) return;
        String dia = Instant.ofEpochMilli(alerta.getPostTime()).atZone(ZoneId.systemDefault()).toLocalDate().toString();
        String fragmento = "sugestao=" + transacao.tipo + "," + transacao.centavos + "," + dia;
        Uri destino = app.buildUpon().encodedFragment(fragmento).build();
        Intent abrir = new Intent(Intent.ACTION_VIEW, destino);
        int id = alerta.getKey().hashCode();
        PendingIntent acao = PendingIntent.getActivity(this, id, abrir,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        NotificationManager gerente = getSystemService(NotificationManager.class);
        if (!gerente.areNotificationsEnabled()) return;
        gerente.createNotificationChannel(new NotificationChannel(
            CANAL, "Sugestões de lançamentos", NotificationManager.IMPORTANCE_DEFAULT));
        gerente.notify(alerta.getKey(), id, new Notification.Builder(this, CANAL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Meu Financeiro")
            .setContentText("Toque para revisar uma sugestão de lançamento.")
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(acao).setAutoCancel(true).build());
    }
}
