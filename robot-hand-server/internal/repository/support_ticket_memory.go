package repository

import (
	"context"
	"sync"

	"robot-hand-server/internal/domain"
)

type InMemorySupportTicketRepository struct {
	mu      sync.Mutex
	tickets []*domain.SupportTicket
}

func NewInMemorySupportTicketRepository() *InMemorySupportTicketRepository {
	return &InMemorySupportTicketRepository{
		tickets: make([]*domain.SupportTicket, 0),
	}
}

func (r *InMemorySupportTicketRepository) Create(_ context.Context, ticket *domain.SupportTicket) error {
	r.mu.Lock()
	defer r.mu.Unlock()

	copyTicket := *ticket
	r.tickets = append(r.tickets, &copyTicket)
	return nil
}

func (r *InMemorySupportTicketRepository) DeleteByUserUUID(_ context.Context, userUUID string) error {
	r.mu.Lock()
	defer r.mu.Unlock()

	filtered := r.tickets[:0]
	for _, ticket := range r.tickets {
		if ticket.UserUUID != userUUID {
			filtered = append(filtered, ticket)
		}
	}
	r.tickets = filtered
	return nil
}
