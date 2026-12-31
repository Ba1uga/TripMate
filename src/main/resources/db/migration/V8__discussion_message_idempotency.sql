ALTER TABLE discussion_messages ADD COLUMN client_message_id VARCHAR(100);
ALTER TABLE discussion_messages DROP CONSTRAINT IF EXISTS uq_discussion_messages_client;
ALTER TABLE discussion_messages ADD CONSTRAINT uq_discussion_messages_client UNIQUE (group_id, sender_id, client_message_id);
