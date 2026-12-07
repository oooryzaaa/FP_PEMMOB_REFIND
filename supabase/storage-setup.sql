insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
  'refind-photos',
  'refind-photos',
  true,
  10485760,
  array['image/jpeg']
)
on conflict (id) do update
set public = excluded.public,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "Allow anonymous ReFind photo uploads" on storage.objects;

create policy "Allow anonymous ReFind photo uploads"
on storage.objects
for insert
to anon
with check (
  bucket_id = 'refind-photos'
  and (name like 'reports/%' or name like 'items/%')
);
