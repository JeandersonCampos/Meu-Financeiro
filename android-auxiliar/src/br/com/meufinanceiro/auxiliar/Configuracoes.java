package br.com.meufinanceiro.auxiliar;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.widget.*;
import java.util.*;

public final class Configuracoes extends Activity {
    static final String PREFS = "financeiro";
    static final String URL = "url";
    static final String BANCOS = "bancos";

    static boolean enderecoValido(Uri uri) {
        return "https".equals(uri.getScheme()) && uri.getHost() != null &&
            uri.getUserInfo() == null && uri.getFragment() == null && uri.getQuery() == null;
    }

    @Override public void onCreate(Bundle estado) {
        super.onCreate(estado);
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        ScrollView rolagem = new ScrollView(this);
        LinearLayout tela = new LinearLayout(this);
        tela.setOrientation(LinearLayout.VERTICAL);
        int margem = Math.round(20 * getResources().getDisplayMetrics().density);
        tela.setPadding(margem, margem, margem, margem);
        rolagem.addView(tela);
        setContentView(rolagem);

        TextView instrucoes = new TextView(this);
        instrucoes.setText("Cole o endereço HTTPS do Meu Financeiro e selecione os apps dos seus bancos. "
            + "Os alertas são analisados no celular. Você revisa cada sugestão antes de salvar.");
        tela.addView(instrucoes);
        EditText url = new EditText(this);
        url.setHint("Endereço do Meu Financeiro");
        url.setSingleLine(true);
        url.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        url.setText(prefs.getString(URL, ""));
        tela.addView(url);

        Button acesso = new Button(this);
        acesso.setText("Autorizar acesso às notificações");
        acesso.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        tela.addView(acesso);

        Button salvar = new Button(this);
        salvar.setText("Salvar configuração");
        tela.addView(salvar);
        Set<String> selecionados = prefs.getStringSet(BANCOS, Collections.emptySet());
        Map<String, CheckBox> opcoes = new LinkedHashMap<>();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = getPackageManager().queryIntentActivities(launcher, 0);
        apps.sort(new ResolveInfo.DisplayNameComparator(getPackageManager()));
        for (ResolveInfo app : apps) {
            String pacote = app.activityInfo.packageName;
            if (pacote.equals(getPackageName()) || opcoes.containsKey(pacote)) continue;
            CheckBox opcao = new CheckBox(this);
            opcao.setText(app.loadLabel(getPackageManager()));
            opcao.setChecked(selecionados.contains(pacote));
            opcoes.put(pacote, opcao);
            tela.addView(opcao);
        }
        salvar.setOnClickListener(v -> {
            String endereco = url.getText().toString().trim();
            if (!enderecoValido(Uri.parse(endereco))) {
                url.setError("Informe o endereço HTTPS do app, sem parâmetros.");
                return;
            }
            Set<String> bancos = new HashSet<>();
            opcoes.forEach((pacote, opcao) -> { if (opcao.isChecked()) bancos.add(pacote); });
            prefs.edit().putString(URL, endereco).putStringSet(BANCOS, bancos).apply();
            Toast.makeText(this, "Configuração salva", Toast.LENGTH_SHORT).show();
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
            }
        });
    }
}
