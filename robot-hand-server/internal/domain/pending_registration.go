package domain

import "time"

type PendingRegistration struct {
	Email        string
	PasswordHash string
	Name         string
	Surname      string
	CodeHash     string
	ExpiresAt    time.Time
}
