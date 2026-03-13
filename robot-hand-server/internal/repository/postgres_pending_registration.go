package repository

import (
	"context"
	"database/sql"
	"errors"
	"strings"
	"time"

	"robot-hand-server/internal/domain"
)

type PostgresPendingRegistrationRepository struct {
	db *sql.DB
}

func NewPostgresPendingRegistrationRepository(db *sql.DB) *PostgresPendingRegistrationRepository {
	return &PostgresPendingRegistrationRepository{db: db}
}

func (r *PostgresPendingRegistrationRepository) Save(ctx context.Context, registration *domain.PendingRegistration) error {
	normalizedEmail := strings.ToLower(strings.TrimSpace(registration.Email))

	_, err := r.db.ExecContext(ctx, `
		INSERT INTO pending_registrations (email, password_hash, name, surname, code_hash, expires_at)
		VALUES ($1, $2, $3, $4, $5, $6)
		ON CONFLICT (email) DO UPDATE
		SET password_hash = EXCLUDED.password_hash,
			name = EXCLUDED.name,
			surname = EXCLUDED.surname,
			code_hash = EXCLUDED.code_hash,
			expires_at = EXCLUDED.expires_at,
			used_at = NULL,
			created_at = NOW()
	`, normalizedEmail, registration.PasswordHash, registration.Name, registration.Surname, registration.CodeHash, registration.ExpiresAt.UTC())
	return err
}

func (r *PostgresPendingRegistrationRepository) Consume(ctx context.Context, email, codeHash string, now time.Time) (*domain.PendingRegistration, error) {
	normalizedEmail := strings.ToLower(strings.TrimSpace(email))
	consumedAt := now.UTC()

	var registration domain.PendingRegistration
	err := r.db.QueryRowContext(ctx, `
		UPDATE pending_registrations
		SET used_at = $3
		WHERE email = $1
			AND code_hash = $2
			AND used_at IS NULL
			AND expires_at >= $3
		RETURNING email, password_hash, name, surname, code_hash, expires_at
	`, normalizedEmail, codeHash, consumedAt).Scan(
		&registration.Email,
		&registration.PasswordHash,
		&registration.Name,
		&registration.Surname,
		&registration.CodeHash,
		&registration.ExpiresAt,
	)
	if err != nil {
		if errors.Is(err, sql.ErrNoRows) {
			return nil, nil
		}
		return nil, err
	}

	return &registration, nil
}
