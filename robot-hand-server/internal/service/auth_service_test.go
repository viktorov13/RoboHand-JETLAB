package service

import (
	"context"
	"errors"
	"strings"
	"testing"
	"time"

	"robot-hand-server/internal/auth"
	"robot-hand-server/internal/repository"
)

type tokenManagerStub struct{}

func (tokenManagerStub) Generate(userUUID string) (string, error) {
	return "token-for-" + userUUID, nil
}

func (tokenManagerStub) Parse(tokenString string) (string, error) {
	return strings.TrimPrefix(tokenString, "token-for-"), nil
}

func (tokenManagerStub) ParseDetailed(tokenString string) (auth.ParsedToken, error) {
	return auth.ParsedToken{
		Subject:   strings.TrimPrefix(tokenString, "token-for-"),
		ExpiresAt: time.Now().Add(time.Hour),
	}, nil
}

type authMailerStub struct {
	registrationEmail string
	registrationCode  string
}

func (m *authMailerStub) SendPasswordResetCode(context.Context, string, string) error {
	return nil
}

func (m *authMailerStub) SendRegistrationCode(_ context.Context, email, code string) error {
	m.registrationEmail = email
	m.registrationCode = code
	return nil
}

func TestAuthServiceRegistrationRequiresVerificationCode(t *testing.T) {
	ctx := context.Background()
	mailer := &authMailerStub{}

	service := NewAuthService(
		repository.NewInMemoryUserRepository(),
		repository.NewInMemoryRevokedTokenRepository(),
		repository.NewInMemoryPasswordResetCodeRepository(),
		repository.NewInMemoryPendingRegistrationRepository(),
		tokenManagerStub{},
		mailer,
		15*time.Minute,
		"secret",
	)

	err := service.RequestRegistrationCode(ctx, RegisterRequest{
		Email:    "User@example.com",
		Password: "password123",
		Name:     "Ivan",
		Surname:  "Petrov",
	})
	if err != nil {
		t.Fatalf("RequestRegistrationCode returned error: %v", err)
	}

	if mailer.registrationEmail != "user@example.com" {
		t.Fatalf("registration email = %q, want %q", mailer.registrationEmail, "user@example.com")
	}
	if len(mailer.registrationCode) != 6 {
		t.Fatalf("registration code length = %d, want 6", len(mailer.registrationCode))
	}

	_, err = service.users.FindByEmail(ctx, "user@example.com")
	if !errors.Is(err, repository.ErrUserNotFound) {
		t.Fatalf("user should not exist before confirmation, got err=%v", err)
	}

	resp, err := service.ConfirmRegistration(ctx, ConfirmRegistrationRequest{
		Email: "user@example.com",
		Code:  mailer.registrationCode,
	})
	if err != nil {
		t.Fatalf("ConfirmRegistration returned error: %v", err)
	}

	if resp.Token == "" || resp.UUID == "" {
		t.Fatalf("confirm response must contain token and uuid, got %+v", resp)
	}

	user, err := service.users.FindByEmail(ctx, "user@example.com")
	if err != nil {
		t.Fatalf("FindByEmail returned error after confirmation: %v", err)
	}
	if user.Name != "Ivan" || user.Surname != "Petrov" {
		t.Fatalf("unexpected user data after confirmation: %+v", user)
	}
}
