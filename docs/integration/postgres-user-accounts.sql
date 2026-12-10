BEGIN;

-- Running upgrade 20261122_0006 -> 20261201_0007

CREATE TABLE user_accounts (
    id UUID NOT NULL, 
    email VARCHAR(255) NOT NULL, 
    full_name VARCHAR(255) NOT NULL, 
    password_hash VARCHAR(255) NOT NULL, 
    profile_facts_json JSONB, 
    profile_confirmed_at TIMESTAMP WITH TIME ZONE, 
    created_at TIMESTAMP WITH TIME ZONE NOT NULL, 
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL, 
    CONSTRAINT pk_user_accounts PRIMARY KEY (id), 
    CONSTRAINT uq_user_accounts_email UNIQUE (email)
);

CREATE TABLE auth_sessions (
    id UUID NOT NULL, 
    user_id UUID NOT NULL, 
    token_hash VARCHAR(64) NOT NULL, 
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL, 
    created_at TIMESTAMP WITH TIME ZONE NOT NULL, 
    CONSTRAINT pk_auth_sessions PRIMARY KEY (id), 
    CONSTRAINT fk_auth_sessions_user_id_user_accounts FOREIGN KEY(user_id) REFERENCES user_accounts (id) ON DELETE CASCADE, 
    CONSTRAINT uq_auth_sessions_token_hash UNIQUE (token_hash)
);

CREATE INDEX ix_auth_sessions_user_id ON auth_sessions (user_id);

CREATE INDEX ix_auth_sessions_expires_at ON auth_sessions (expires_at);

ALTER TABLE "user_accounts" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "auth_sessions" ENABLE ROW LEVEL SECURITY;

DO $$ BEGIN
                IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'sarkarseva_api') THEN
                    GRANT SELECT, INSERT, UPDATE, DELETE
                        ON TABLE "user_accounts", "auth_sessions"
                        TO sarkarseva_api;
                    DROP POLICY IF EXISTS sarkarseva_api_user_accounts_all ON "user_accounts";
                    CREATE POLICY sarkarseva_api_user_accounts_all
                        ON "user_accounts" FOR ALL TO sarkarseva_api
                        USING (true) WITH CHECK (true);
                    DROP POLICY IF EXISTS sarkarseva_api_auth_sessions_all ON "auth_sessions";
                    CREATE POLICY sarkarseva_api_auth_sessions_all
                        ON "auth_sessions" FOR ALL TO sarkarseva_api
                        USING (true) WITH CHECK (true);
                END IF;
            END $$;

UPDATE alembic_version SET version_num='20261201_0007' WHERE alembic_version.version_num = '20261122_0006';

COMMIT;

