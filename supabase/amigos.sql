-- Forja · Amigos (versión 1.9)
-- Perfil público mínimo (código + apodo), solicitudes de amistad y resumen compartido solo si la persona lo activa.
-- Todo el acceso entre cuentas pasa por funciones que revisan auth.uid(); las tablas solo dejan leer lo propio.

create schema if not exists private;
revoke all on schema private from public, anon, authenticated;

-- Código de 8 caracteres sin letras que se confunden (sin I, O, 0 ni 1)
create or replace function private.forja_code()
returns text
language plpgsql
volatile
set search_path = ''
as $$
declare
  abc constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  rnd bytea := extensions.gen_random_bytes(8);
  out_code text := '';
begin
  for i in 0..7 loop
    out_code := out_code || substr(abc, (get_byte(rnd, i) % 32) + 1, 1);
  end loop;
  return out_code;
end;
$$;
revoke execute on function private.forja_code() from public, anon, authenticated;

create table if not exists public.forja_profiles (
  user_id uuid primary key references auth.users (id) on delete cascade,
  code text not null unique check (code ~ '^[A-HJ-NP-Z2-9]{8}$'),
  nick text not null default '' check (char_length(nick) <= 20),
  share boolean not null default false,
  stats jsonb not null default '{}'::jsonb check (jsonb_typeof(stats) = 'object' and pg_column_size(stats) <= 8192),
  updated_at timestamptz not null default now()
);
alter table public.forja_profiles enable row level security;
drop policy if exists "forja_profiles: ver el propio" on public.forja_profiles;
create policy "forja_profiles: ver el propio" on public.forja_profiles
  for select to authenticated using ((select auth.uid()) = user_id);
revoke all on public.forja_profiles from anon, authenticated;
grant select on public.forja_profiles to authenticated;

create table if not exists public.forja_friends (
  a uuid not null references auth.users (id) on delete cascade, -- quien envía la solicitud
  b uuid not null references auth.users (id) on delete cascade, -- quien la recibe
  status text not null default 'pending' check (status in ('pending', 'accepted')),
  created_at timestamptz not null default now(),
  primary key (a, b),
  check (a <> b)
);
create index if not exists forja_friends_b_idx on public.forja_friends (b);
alter table public.forja_friends enable row level security;
drop policy if exists "forja_friends: ver las propias" on public.forja_friends;
create policy "forja_friends: ver las propias" on public.forja_friends
  for select to authenticated using ((select auth.uid()) in (a, b));
revoke all on public.forja_friends from anon, authenticated;
grant select on public.forja_friends to authenticated;

-- Crea o actualiza el perfil propio y devuelve el código. Si no comparte, no se guarda ningún resumen.
create or replace function public.forja_me(p_nick text, p_share boolean, p_stats jsonb)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
  uid uuid := (select auth.uid());
  my_code text;
  sh boolean := coalesce(p_share, false);
  st jsonb := case when sh and jsonb_typeof(p_stats) = 'object' then p_stats else '{}'::jsonb end;
  nk text := left(btrim(coalesce(p_nick, '')), 20);
begin
  if uid is null then raise exception 'sin sesion'; end if;
  select code into my_code from public.forja_profiles where user_id = uid;
  if my_code is not null then
    update public.forja_profiles set nick = nk, share = sh, stats = st, updated_at = now() where user_id = uid;
    return my_code;
  end if;
  for i in 1..6 loop
    begin
      insert into public.forja_profiles (user_id, code, nick, share, stats)
      values (uid, private.forja_code(), nk, sh, st)
      on conflict (user_id) do nothing
      returning code into my_code;
      if my_code is null then
        select code into my_code from public.forja_profiles where user_id = uid;
      end if;
      return my_code;
    exception when unique_violation then
      null; -- el código ya existía: se intenta con otro
    end;
  end loop;
  raise exception 'no se pudo crear el codigo';
end;
$$;

-- Envía una solicitud por código. Si esa persona ya te la había enviado, quedan como amigos.
create or replace function public.forja_add_friend(p_code text)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
  uid uuid := (select auth.uid());
  target uuid;
  target_nick text;
  pending_count int;
begin
  if uid is null then raise exception 'sin sesion'; end if;
  if not exists (select 1 from public.forja_profiles where user_id = uid) then raise exception 'sin perfil'; end if;
  select user_id, nick into target, target_nick
  from public.forja_profiles
  where code = upper(regexp_replace(coalesce(p_code, ''), '[^A-Za-z0-9]', '', 'g'));
  if target is null then raise exception 'codigo no encontrado'; end if;
  if target = uid then raise exception 'codigo propio'; end if;
  if exists (select 1 from public.forja_friends where a = target and b = uid) then
    update public.forja_friends set status = 'accepted' where a = target and b = uid;
    return target_nick;
  end if;
  if exists (select 1 from public.forja_friends where a = uid and b = target) then
    return target_nick;
  end if;
  select count(*) into pending_count from public.forja_friends where a = uid and status = 'pending';
  if pending_count >= 30 then raise exception 'demasiadas solicitudes'; end if;
  insert into public.forja_friends (a, b) values (uid, target);
  return target_nick;
end;
$$;

-- Acepta o rechaza una solicitud recibida
create or replace function public.forja_answer_friend(p_user uuid, p_accept boolean)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  uid uuid := (select auth.uid());
begin
  if uid is null then raise exception 'sin sesion'; end if;
  if p_accept then
    update public.forja_friends set status = 'accepted' where a = p_user and b = uid and status = 'pending';
  else
    delete from public.forja_friends where a = p_user and b = uid and status = 'pending';
  end if;
end;
$$;

-- Quita a un amigo o cancela una solicitud, en cualquier dirección
create or replace function public.forja_remove_friend(p_user uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  uid uuid := (select auth.uid());
begin
  if uid is null then raise exception 'sin sesion'; end if;
  delete from public.forja_friends where (a = uid and b = p_user) or (a = p_user and b = uid);
end;
$$;

-- Lista de amigos y solicitudes. El resumen solo sale si son amigos y la otra persona comparte.
create or replace function public.forja_friends_list()
returns table (user_id uuid, nick text, state text, share boolean, stats jsonb, since timestamptz)
language sql
stable
security definer
set search_path = ''
as $$
  select o.other,
         coalesce(p.nick, ''),
         case when f.status = 'accepted' then 'friend' when f.a = (select auth.uid()) then 'out' else 'in' end,
         f.status = 'accepted' and coalesce(p.share, false),
         case when f.status = 'accepted' and p.share then p.stats end,
         f.created_at
  from public.forja_friends f
  cross join lateral (select case when f.a = (select auth.uid()) then f.b else f.a end as other) o
  left join public.forja_profiles p on p.user_id = o.other
  where (select auth.uid()) in (f.a, f.b)
  order by f.created_at;
$$;

revoke execute on function public.forja_me(text, boolean, jsonb) from public, anon;
revoke execute on function public.forja_add_friend(text) from public, anon;
revoke execute on function public.forja_answer_friend(uuid, boolean) from public, anon;
revoke execute on function public.forja_remove_friend(uuid) from public, anon;
revoke execute on function public.forja_friends_list() from public, anon;
grant execute on function public.forja_me(text, boolean, jsonb) to authenticated;
grant execute on function public.forja_add_friend(text) to authenticated;
grant execute on function public.forja_answer_friend(uuid, boolean) to authenticated;
grant execute on function public.forja_remove_friend(uuid) to authenticated;
grant execute on function public.forja_friends_list() to authenticated;
