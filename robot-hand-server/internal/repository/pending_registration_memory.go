package repository

import (
	"context"
	"strings"
	"sync"
	"time"

	"robot-hand-server/internal/domain"
)

type InMemoryPendingRegistrationRepository struct {
	mu    sync.Mutex
	items map[string]*pendingRegistrationItem
}

type pendingRegistrationItem struct {
	registration domain.PendingRegistration
	used         bool
}

func NewInMemoryPendingRegistrationRepository() *InMemoryPendingRegistrationRepository {
	return &InMemoryPendingRegistrationRepository{
		items: make(map[string]*pendingRegistrationItem),
	}
}

func (r *InMemoryPendingRegistrationRepository) Save(_ context.Context, registration *domain.PendingRegistration) error {
	r.mu.Lock()
	defer r.mu.Unlock()

	copyRegistration := *registration
	copyRegistration.Email = strings.ToLower(strings.TrimSpace(copyRegistration.Email))
	r.items[copyRegistration.Email] = &pendingRegistrationItem{
		registration: copyRegistration,
	}
	return nil
}

func (r *InMemoryPendingRegistrationRepository) Consume(_ context.Context, email, codeHash string, now time.Time) (*domain.PendingRegistration, error) {
	r.mu.Lock()
	defer r.mu.Unlock()

	normalizedEmail := strings.ToLower(strings.TrimSpace(email))
	item, exists := r.items[normalizedEmail]
	if !exists || item.used || item.registration.ExpiresAt.Before(now) || item.registration.CodeHash != codeHash {
		return nil, nil
	}

	item.used = true
	copyRegistration := item.registration
	return &copyRegistration, nil
}
