create table if not exists public.shelf_records (
 owner uuid not null default auth.uid() references auth.users on delete cascade,
 key text not null,
 modified bigint not null,
 payload jsonb,
 primary key(owner,key)
);
alter table public.shelf_records enable row level security;
drop policy if exists personal_library on public.shelf_records;
create policy personal_library on public.shelf_records for all to authenticated
 using (owner = auth.uid()) with check (owner = auth.uid());
grant select,insert,update on public.shelf_records to authenticated;
create or replace function public.save_shelf(items jsonb) returns void
 language sql security invoker set search_path = public as $$
 insert into shelf_records(key,modified,payload)
 select key, modified, payload from jsonb_to_recordset(items) as t(key text,modified bigint,payload jsonb)
 on conflict(owner,key) do update set modified=excluded.modified,payload=excluded.payload
 where excluded.modified>shelf_records.modified;
$$;
revoke execute on function public.save_shelf(jsonb) from public;
grant execute on function public.save_shelf(jsonb) to authenticated;
