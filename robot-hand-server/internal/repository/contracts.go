package repository

import (
	"context"
	"time"

	"robot-hand-server/internal/domain"
)

type UserRepository interface {
	Create(ctx context.Context, user *domain.User) error
	FindByEmail(ctx context.Context, email string) (*domain.User, error)
	FindByUUID(ctx context.Context, uuid string) (*domain.User, error)
	Update(ctx context.Context, user *domain.User) error
	UpdatePasswordHashByEmail(ctx context.Context, email, passwordHash string) error
	DeleteByUUID(ctx context.Context, uuid string) error
}

type RevokedTokenRepository interface {
	Revoke(ctx context.Context, token string, expiresAt time.Time) error
	IsRevoked(ctx context.Context, token string) (bool, error)
}

type SupportTicketRepository interface {
	Create(ctx context.Context, ticket *domain.SupportTicket) error
	DeleteByUserUUID(ctx context.Context, userUUID string) error
}

type PasswordResetCodeRepository interface {
	Save(ctx context.Context, email, codeHash string, expiresAt time.Time) error
	Consume(ctx context.Context, email, codeHash string, now time.Time) (bool, error)
}

type PendingRegistrationRepository interface {
	Save(ctx context.Context, registration *domain.PendingRegistration) error
	Consume(ctx context.Context, email, codeHash string, now time.Time) (*domain.PendingRegistration, error)
}
