-- Scorciatoie: comandi mandati da internet al telefono.
-- Oggetti nuovi e separati (prefisso sc_): il Calendario non viene toccato.
-- Il telefono tiene un segreto; chi manda conosce solo il suo SHA-256 e non può leggere niente.
-- Un comando resta al massimo 10 minuti e sparisce appena il telefono lo ritira.

create table if not exists public.sc_comandi (
  id bigint generated always as identity primary key,
  canale text not null,
  testo text not null,
  creato timestamptz not null default now()
);
alter table public.sc_comandi enable row level security;   -- nessuna regola: nessun accesso diretto
revoke all on public.sc_comandi from anon, authenticated;
create index if not exists sc_comandi_canale on public.sc_comandi (canale);

create or replace function public.sc_comando_invia(p_codice text, p_testo text default '')
returns text language plpgsql security definer set search_path = '' as $$
begin
  if p_codice is null or p_codice !~ '^[0-9a-f]{64}$' then raise exception 'codice non valido'; end if;
  if length(coalesce(p_testo, '')) > 500 then raise exception 'testo troppo lungo'; end if;
  perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtext('sc_comandi'));
  delete from public.sc_comandi where creato < now() - interval '10 minutes';
  if (select count(*) from public.sc_comandi where canale = p_codice) >= 10
     or (select count(*) from public.sc_comandi) >= 200 then
    raise exception 'troppi comandi in attesa';
  end if;
  insert into public.sc_comandi (canale, testo) values (p_codice, coalesce(p_testo, ''));
  return 'ok';
end $$;

create or replace function public.sc_comando_ritira(p_segreto text)
returns setof text language plpgsql security definer set search_path = '' as $$
begin
  if p_segreto is null or p_segreto !~ '^[0-9a-f]{48}$' then raise exception 'segreto non valido'; end if;
  return query
    with presi as (
      delete from public.sc_comandi
      where canale = encode(sha256(convert_to(p_segreto, 'UTF8')), 'hex')
        and creato >= now() - interval '10 minutes'
      returning id, testo
    )
    select testo from presi order by id;
end $$;

revoke all on function public.sc_comando_invia(text, text) from public;
revoke all on function public.sc_comando_ritira(text) from public;
grant execute on function public.sc_comando_invia(text, text) to anon, authenticated;
grant execute on function public.sc_comando_ritira(text) to anon, authenticated;
