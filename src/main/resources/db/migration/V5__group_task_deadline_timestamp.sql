-- dead_line was a date, so deadlines could not carry a time. Existing deadlines become the end of that day.
ALTER TABLE group_tasks ALTER COLUMN dead_line TYPE timestamp(6) USING dead_line + time '23:59:59';
