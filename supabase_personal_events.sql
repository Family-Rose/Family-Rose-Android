-- Family Rose: Personal Calendar Events (Jalali / Hijri / Gregorian)
CREATE TABLE IF NOT EXISTS public.personal_events (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  family_id uuid NOT NULL REFERENCES public.families(id) ON DELETE CASCADE,
  member_id uuid NOT NULL REFERENCES public.family_members(id) ON DELETE CASCADE,
  title text NOT NULL,
  category text NOT NULL DEFAULT 'custom',
  calendar_type text NOT NULL DEFAULT 'jalali' CHECK (calendar_type IN ('jalali', 'hijri', 'gregorian')),
  event_month smallint NOT NULL CHECK (event_month BETWEEN 1 AND 12),
  event_day smallint NOT NULL CHECK (event_day BETWEEN 1 AND 31),
  event_year smallint,
  color_hex text NOT NULL DEFAULT '#D88C9A',
  is_recurring boolean NOT NULL DEFAULT true,
  notify_enabled boolean NOT NULL DEFAULT true,
  notes text,
  created_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.personal_events ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "personal_events_family_all" ON public.personal_events;
CREATE POLICY "personal_events_family_all" ON public.personal_events
  FOR ALL USING (family_id = public.current_family_id())
  WITH CHECK (family_id = public.current_family_id());
