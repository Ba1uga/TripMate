CREATE TABLE friend_remarks (
    owner_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    friend_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    remark VARCHAR(50) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (owner_user_id, friend_user_id),
    CHECK (owner_user_id <> friend_user_id),
    CHECK (remark !~ E'[\\r\\n]')
);
