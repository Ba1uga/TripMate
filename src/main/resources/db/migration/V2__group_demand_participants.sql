CREATE TABLE group_demand_participants (
    group_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    CONSTRAINT pk_group_demand_participants PRIMARY KEY (group_id, user_id),
    CONSTRAINT fk_group_demand_participants_demand
        FOREIGN KEY (group_id) REFERENCES group_demands (group_id) ON DELETE CASCADE,
    CONSTRAINT fk_group_demand_participants_member
        FOREIGN KEY (group_id, user_id) REFERENCES group_members (group_id, user_id) ON DELETE CASCADE
);

COMMENT ON TABLE group_demand_participants IS '群组公共需求中由群主选择的出行成员快照';

INSERT INTO group_demand_participants (group_id, user_id)
SELECT d.group_id, m.user_id
FROM group_demands d
JOIN group_members m ON m.group_id = d.group_id AND m.left_at IS NULL;
