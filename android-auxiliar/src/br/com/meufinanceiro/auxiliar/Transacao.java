package br.com.meufinanceiro.auxiliar;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Transacao {
    private static final Pattern VALOR = Pattern.compile(
        "R\\$\\s*((?:[0-9]{1,3}(?:\\.[0-9]{3})+|[0-9]+),[0-9]{2})(?![\\d,])");
    private static final Pattern ENTRADA = Pattern.compile(
        "\\b(pix recebido|recebeu um pix|recebeu pix|transferencia recebida)\\b");
    private static final Pattern SAIDA = Pattern.compile(
        "\\b(pix enviado|enviou um pix|enviou pix|compra aprovada|pagamento efetuado|transferencia enviada)\\b");
    private static final Pattern IGNORAR = Pattern.compile(
        "\\b(recusad[oa]|negad[oa]|cancelad[oa]|estorn\\w*|agendad[oa]|pendente|expirad[oa]|tentativa|nao aprovad[oa])\\b");
    final String tipo;
    final long centavos;

    private Transacao(String tipo, long centavos) {
        this.tipo = tipo;
        this.centavos = centavos;
    }

    static Transacao ler(String texto) {
        String normal = Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        boolean entrada = ENTRADA.matcher(normal).find();
        boolean saida = SAIDA.matcher(normal).find();
        if (entrada == saida || IGNORAR.matcher(normal).find()) return null;
        Matcher valores = VALOR.matcher(texto.replace('\u00a0', ' ').replace('\u202f', ' '));
        if (!valores.find()) return null;
        String digitos = valores.group(1).replace(".", "").replace(",", "");
        while (valores.find()) {
            if (!digitos.equals(valores.group(1).replace(".", "").replace(",", ""))) return null;
        }
        if (digitos.length() > 12) return null;
        long centavos = Long.parseLong(digitos);
        return centavos > 0 ? new Transacao(entrada ? "entrada" : "saida", centavos) : null;
    }
}
