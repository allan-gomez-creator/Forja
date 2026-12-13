-- Esquema de Forja en Supabase (proyecto "forja", región sa-east-1)
-- Una fila por usuario con todo su estado en JSON.

create table public.forja_data (
  user_id uuid primary key references auth.users(id) on delete cascade,
  data jsonb not null default '{}'::jsonb,
  updated_at timestamptz not null default now()
);

alter table public.forja_data enable row level security;

-- Solo usuarios con sesión iniciada llegan a la tabla, y solo para leer, crear y actualizar
revoke all on table public.forja_data from anon;
revoke delete, truncate, references, trigger on table public.forja_data from authenticated;
grant select, insert, update on table public.forja_data to authenticated;

-- Cada usuario ve, crea y edita solo su propia fila
create policy "forja_select_own" on public.forja_data
  for select to authenticated
  using ((select auth.uid()) = user_id);

create policy "forja_insert_own" on public.forja_data
  for insert to authenticated
  with check ((select auth.uid()) = user_id);

create policy "forja_update_own" on public.forja_data
  for update to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);
