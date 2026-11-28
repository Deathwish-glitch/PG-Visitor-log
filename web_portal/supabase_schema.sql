-- Shri Ganesh Boys PG — Supabase Postgres Schema & Row Level Security (RLS)
-- Run this SQL once in Supabase Dashboard -> SQL Editor.

create table if not exists public.visitors (
  id uuid primary key default gen_random_uuid(),
  entry_id text not null unique,
  request_id text not null unique,
  visitor_name text not null check (char_length(visitor_name) between 2 and 80),
  purpose text not null,
  resident_room text not null check (char_length(resident_room) between 1 and 100),
  mobile_number text,
  visitor_count integer not null default 1 check (visitor_count between 1 and 20),
  vehicle_number text,
  remarks text,
  submission_channel text not null default 'WEB',
  visit_status text not null default 'CHECKED_IN' check (visit_status in ('CHECKED_IN', 'CHECKED_OUT')),
  privacy_acknowledged boolean not null default true check (privacy_acknowledged = true),
  submitted_at timestamptz not null default now(),
  checked_out_at timestamptz,
  check_in_ist text,
  check_out_ist text,
  date_key text not null
);

create table if not exists public.resident_movements (
  id uuid primary key default gen_random_uuid(),
  entry_id text not null unique,
  request_id text not null unique,
  student_name text not null check (char_length(student_name) between 2 and 80),
  room_number text not null check (char_length(room_number) between 1 and 30),
  resident_id text not null check (char_length(resident_id) between 2 and 40),
  mobile_number text not null check (char_length(mobile_number) between 10 and 15),
  purpose text not null,
  time_out_ist text not null,
  time_in_ist text not null,
  expected_return_time text not null,
  submission_channel text not null default 'QR_WEB',
  movement_status text not null default 'OUT' check (movement_status in ('OUT', 'RETURNED')),
  privacy_acknowledged boolean not null default true check (privacy_acknowledged = true),
  submitted_at timestamptz not null default now(),
  returned_at timestamptz,
  returned_at_ist text,
  date_key text not null
);

alter table public.visitors enable row level security;
alter table public.resident_movements enable row level security;

-- Public QR Visitors & Residents (No Login Required): INSERT-only
drop policy if exists "Allow public QR visitor insert" on public.visitors;
create policy "Allow public QR visitor insert"
  on public.visitors
  for insert
  to anon, authenticated
  with check (
    visit_status = 'CHECKED_IN'
    and checked_out_at is null
    and privacy_acknowledged = true
  );

drop policy if exists "Allow public QR resident movement insert" on public.resident_movements;
create policy "Allow public QR resident movement insert"
  on public.resident_movements
  for insert
  to anon, authenticated
  with check (
    movement_status = 'OUT'
    and returned_at is null
    and privacy_acknowledged = true
  );

-- Authenticated Admin Dashboard: SELECT and status transition UPDATE only
drop policy if exists "Allow authenticated admin read visitors" on public.visitors;
create policy "Allow authenticated admin read visitors"
  on public.visitors
  for select
  to authenticated
  using (true);

drop policy if exists "Allow authenticated admin checkout visitors" on public.visitors;
create policy "Allow authenticated admin checkout visitors"
  on public.visitors
  for update
  to authenticated
  using (visit_status = 'CHECKED_IN')
  with check (visit_status = 'CHECKED_OUT');

drop policy if exists "Allow authenticated admin read residents" on public.resident_movements;
create policy "Allow authenticated admin read residents"
  on public.resident_movements
  for select
  to authenticated
  using (true);

drop policy if exists "Allow authenticated admin mark returned" on public.resident_movements;
create policy "Allow authenticated admin mark returned"
  on public.resident_movements
  for update
  to authenticated
  using (movement_status = 'OUT')
  with check (movement_status = 'RETURNED');
