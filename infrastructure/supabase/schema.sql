-- Voktalk Optional Companion Postgres Schema for Supabase
-- Note: Primary real-time social audio state (live rooms, 10 seats, chat, gifts, calls)
-- lives in Firebase Cloud Firestore.
-- Run this SQL in Supabase SQL Editor to store backend JWT audit logs,
-- BIG BOSS Super Admin audit mirror, and push device tokens via Railway.

create table if not exists public.call_audit_events (
  id bigint generated always as identity primary key,
  user_id text not null,
  room_name text not null,
  role text not null,
  event_type text not null default 'jitsi_jwt_issued',
  created_at timestamptz not null default now()
);

create index if not exists idx_call_audit_events_user_created
  on public.call_audit_events (user_id, created_at desc);

create index if not exists idx_call_audit_events_created
  on public.call_audit_events (created_at desc);

create table if not exists public.admin_audit_mirror (
  id bigint generated always as identity primary key,
  actor_uid text not null,
  actor_email text not null,
  action text not null,
  room_id text not null default '',
  target_id text not null default '',
  reason text not null default '',
  created_at timestamptz not null default now()
);

create index if not exists idx_admin_audit_mirror_created
  on public.admin_audit_mirror (created_at desc);

create table if not exists public.user_push_tokens (
  user_id text primary key,
  fcm_token text not null,
  platform text not null default 'android',
  updated_at timestamptz not null default now()
);

-- Enable Row Level Security (strictly server-side service_role only via Railway)
alter table public.call_audit_events enable row level security;
alter table public.admin_audit_mirror enable row level security;
alter table public.user_push_tokens enable row level security;

revoke all on public.call_audit_events from anon, authenticated;
revoke all on public.admin_audit_mirror from anon, authenticated;
revoke all on public.user_push_tokens from anon, authenticated;
