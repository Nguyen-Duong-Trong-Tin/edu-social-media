-- SEQUENCE của file lịch .ics: tăng mỗi lần đổi hoặc huỷ lịch
ALTER TABLE meetings ADD COLUMN ics_sequence integer NOT NULL DEFAULT 0;
-- Thời điểm đã gửi nhắc lịch, NULL = chưa gửi
ALTER TABLE meetings ADD COLUMN reminder_sent_at timestamp(6);
