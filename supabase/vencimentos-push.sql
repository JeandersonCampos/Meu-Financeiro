create extension if not exists supabase_vault with schema vault;
create extension if not exists pg_cron;
create extension if not exists pg_net;

create table if not exists public.vencimentos_push_config (
  id integer primary key check (id = 1),
  chave_publica text not null
);
alter table public.vencimentos_push_config enable row level security;
create policy "Ler chave publica push" on public.vencimentos_push_config for select to authenticated using (true);
revoke all on public.vencimentos_push_config from anon, authenticated;
grant select on public.vencimentos_push_config to authenticated, service_role;

create table if not exists public.vencimentos_push_dispositivos (
  user_id uuid not null references auth.users on delete cascade,
  endpoint text not null check (length(endpoint) <= 2048),
  p256dh text not null check (p256dh ~ '^[A-Za-z0-9_-]{87}$'),
  auth text not null check (auth ~ '^[A-Za-z0-9_-]{22}$'),
  ultimo_envio date,
  primary key (user_id, endpoint)
);
alter table public.vencimentos_push_dispositivos enable row level security;
create policy "Gerenciar dispositivo proprio" on public.vencimentos_push_dispositivos
  for all to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));
revoke all on public.vencimentos_push_dispositivos from anon, authenticated;
grant select (user_id, endpoint, p256dh, auth), insert (user_id, endpoint, p256dh, auth),
  update (user_id, endpoint, p256dh, auth), delete on public.vencimentos_push_dispositivos to authenticated;
grant select, update, delete on public.vencimentos_push_dispositivos to service_role;

create or replace function public.vencimentos_push_segredos()
returns table (nome text, valor text) language sql security invoker set search_path = ''
as $$
  select name, decrypted_secret from vault.decrypted_secrets
  where name in ('financeiro_vapid_private', 'financeiro_push_token');
$$;
-- O service_role chama somente esta função dedicada, sem acesso direto ao restante do Vault.
alter function public.vencimentos_push_segredos() security definer;
revoke all on function public.vencimentos_push_segredos() from public, anon, authenticated;
grant execute on function public.vencimentos_push_segredos() to service_role;

create or replace function public.vencimentos_push_pendentes(dia date)
returns table (user_id uuid, endpoint text, p256dh text, auth text)
language sql stable security invoker set search_path = ''
as $$
  select d.user_id, d.endpoint, d.p256dh, d.auth
  from public.vencimentos_push_dispositivos d
  where d.ultimo_envio is distinct from dia and exists (
    select 1 from public.lancamentos l
    where l.user_id = d.user_id and l.data in (dia, dia + 1)
      and l.tipo = 'saida' and l.status = 'pendente' and l.cartao_id is null
  )
  order by d.user_id, d.endpoint
  limit 100;
$$;
revoke all on function public.vencimentos_push_pendentes(date) from public, anon, authenticated;
grant execute on function public.vencimentos_push_pendentes(date) to service_role;

select cron.schedule('meu-financeiro-vencimentos-push', '0 0-3,12-23 * * *', $cron$
  select net.http_post(
    url := 'https://nkcmkgldvglolsrtzkux.supabase.co/functions/v1/vencimentos-push',
    headers := jsonb_build_object('Content-Type', 'application/json', 'x-cron-token', decrypted_secret),
    body := '{}'::jsonb,
    timeout_milliseconds := 60000
  ) from vault.decrypted_secrets where name = 'financeiro_push_token';
$cron$);
