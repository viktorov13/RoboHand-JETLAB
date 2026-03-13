package service

type RegisterRequest struct {
	Email    string
	Password string
	Name     string
	Surname  string
}

type ConfirmRegistrationRequest struct {
	Email string
	Code  string
}

type LoginRequest struct {
	Email    string
	Password string
}

type AuthResponse struct {
	Token string `json:"token"`
	UUID  string `json:"uuid"`
}

type ForgotPasswordRequest struct {
	Email string
}

type ResetPasswordRequest struct {
	Email       string
	Code        string
	NewPassword string
}

type ProfileResponse struct {
	UUID    string `json:"uuid"`
	Email   string `json:"email"`
	Name    string `json:"name"`
	Surname string `json:"surname"`
}

type UpdateProfileRequest struct {
	Email           string
	Name            string
	Surname         string
	CurrentPassword string
	NewPassword     string
}

type DeleteProfileRequest struct {
	CurrentPassword string
}

type CreateSupportTicketRequest struct {
	AuthUserUUID string
	UUID         string
	Email        string
	Header       string
	Text         string
	Image        *SupportImage
}

type SupportImage struct {
	Filename string
	Content  []byte
}
