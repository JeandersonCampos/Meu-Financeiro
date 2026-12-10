# Notificações de vencimento

Somente para o projeto Supabase do Meu Financeiro (`nkcmkgldvglolsrtzkux`).

1. Aplique `vencimentos-push.sql` ao projeto e publique `vencimentos-push` com a verificação JWT do gateway desativada. A função autentica o agendador pelo cabeçalho `x-cron-token`.
2. Gere um par VAPID e um token aleatório de 32 bytes em hexadecimal. Cadastre no Vault a chave privada como `financeiro_vapid_private` e o token como `financeiro_push_token`. Cadastre a chave pública em `public.vencimentos_push_config` com `id = 1`.
3. Somente após configurar o backend, publique o frontend. No aparelho de teste, abra Configurações e ative as notificações. Para verificar a entrega, use uma conta de teste com um lançamento pendente para hoje e acione a função com o token do agendador enquanto o PWA estiver fechado.

O agendamento começa às 8h no horário de Manaus. O texto da notificação não inclui valores ou nomes de contas.
