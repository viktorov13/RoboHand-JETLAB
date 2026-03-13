package controller

import (
	"context"
	"encoding/json"
	"errors"
	"io"
	"log"
	"net/http"
	"strings"
	"sync"
	"time"

	"robot-hand-controller/internal/config"
	"robot-hand-controller/internal/serialio"
	"robot-hand-controller/internal/ws"
)

type Server struct {
	cfg       config.Config
	logger    *log.Logger
	serial    serialio.CommandWriter
	idlePose  IdlePose
	startedAt time.Time

	mu                 sync.Mutex
	activeConn         *ws.Conn
	motionLockedUntil  time.Time
	stoppedUntil       time.Time
	stopRecoveryNeeded bool
	idleTimer          *time.Timer
	idleSequenceID     int64
	idleSequenceCancel context.CancelFunc
	lastServoSignals   map[int]int
}

const (
	stopSettleDelay      = 350 * time.Millisecond
	stopRecoveryDelay    = 180 * time.Millisecond
	stopRecoveryAttempts = 2
)

type response struct {
	OK                bool        `json:"ok"`
	Type              string      `json:"type,omitempty"`
	Error             string      `json:"error,omitempty"`
	MotionLockedUntil string      `json:"motion_locked_until,omitempty"`
	SerialCommand     string      `json:"serial_command,omitempty"`
	SerialCommands    []string    `json:"serial_commands,omitempty"`
	Payload           interface{} `json:"payload,omitempty"`
}

func New(cfg config.Config, logger *log.Logger, writer serialio.CommandWriter, idlePose IdlePose) *Server {
	return &Server{
		cfg:              cfg,
		logger:           logger,
		serial:           writer,
		idlePose:         idlePose,
		startedAt:        time.Now(),
		lastServoSignals: make(map[int]int),
	}
}

func (s *Server) Routes() http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("/status", s.handleStatus)
	mux.HandleFunc("/action", s.handleAction)
	mux.HandleFunc("/servo", s.handleServo)
	mux.HandleFunc(s.cfg.WSPath, s.handleWS)
	mux.HandleFunc("/healthz", s.handleHealthz)
	return mux
}

func (s *Server) handleHealthz(w http.ResponseWriter, _ *http.Request) {
	w.WriteHeader(http.StatusOK)
	_, _ = w.Write([]byte("ok"))
}

type statusResponse struct {
	Status string `json:"status"`
	IP     string `json:"ip"`
	Uptime int64  `json:"uptime"`
}

type actionRequest struct {
	Action  string `json:"action"`
	Command string `json:"command"`
}

type servoHTTPItem struct {
	Servo    int `json:"servo"`
	Position int `json:"position"`
	ID       int `json:"id"`
	Signal   int `json:"signal"`
}

type servoHTTPRequest struct {
	Servos []servoHTTPItem `json:"servos"`
	Time   int             `json:"time"`
}

type baseHTTPResponse struct {
	Result string `json:"result"`
	Error  string `json:"error,omitempty"`
}

func (s *Server) handleStatus(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodGet {
		writeJSON(w, http.StatusMethodNotAllowed, baseHTTPResponse{Result: "error", Error: "method not allowed"})
		return
	}

	writeJSON(w, http.StatusOK, statusResponse{
		Status: "online",
		IP:     r.Host,
		Uptime: int64(time.Since(s.startedAt).Seconds()),
	})
}

func (s *Server) handleAction(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		writeJSON(w, http.StatusMethodNotAllowed, baseHTTPResponse{Result: "error", Error: "method not allowed"})
		return
	}

	var req actionRequest
	if err := json.NewDecoder(r.Body).Decode(&req); err != nil {
		writeJSON(w, http.StatusBadRequest, baseHTTPResponse{Result: "error", Error: "invalid request body"})
		return
	}

	action := strings.ToLower(strings.TrimSpace(req.Action))
	if action == "" {
		action = strings.ToLower(strings.TrimSpace(req.Command))
	}

	switch action {
	case "stop":
		resp := s.handleStop()
		writeControllerResponse(w, resp)
	case "reset", "idle":
		resp := s.handleReset()
		writeControllerResponse(w, resp)
	default:
		writeJSON(w, http.StatusBadRequest, baseHTTPResponse{Result: "error", Error: "unsupported action"})
	}
}

func (s *Server) handleServo(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		writeJSON(w, http.StatusMethodNotAllowed, baseHTTPResponse{Result: "error", Error: "method not allowed"})
		return
	}

	var req servoHTTPRequest
	if err := json.NewDecoder(r.Body).Decode(&req); err != nil {
		writeJSON(w, http.StatusBadRequest, baseHTTPResponse{Result: "error", Error: "invalid request body"})
		return
	}

	inputs := make([]ServoInput, 0, len(req.Servos))
	for _, item := range req.Servos {
		id := item.Servo
		if id == 0 {
			id = item.ID
		}

		signal := item.Position
		if signal == 0 && item.Signal != 0 {
			signal = item.Signal
		}

		if signal >= 0 && signal <= 100 {
			mapped, err := mapPercentToSignal(id, signal)
			if err != nil {
				writeJSON(w, http.StatusBadRequest, baseHTTPResponse{Result: "error", Error: err.Error()})
				return
			}
			signal = mapped
		}

		inputs = append(inputs, ServoInput{
			ID:     id,
			Signal: signal,
		})
	}

	resp := s.handleMove(inputs)
	writeControllerResponse(w, resp)
}

func writeControllerResponse(w http.ResponseWriter, resp response) {
	if !resp.OK {
		status := http.StatusBadRequest
		if resp.Type == "error" && strings.TrimSpace(resp.Error) == "" {
			status = http.StatusInternalServerError
		}
		writeJSON(w, status, baseHTTPResponse{Result: "error", Error: resp.Error})
		return
	}

	writeJSON(w, http.StatusOK, baseHTTPResponse{Result: "ok"})
}

func writeJSON(w http.ResponseWriter, status int, payload interface{}) {
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(status)
	if err := json.NewEncoder(w).Encode(payload); err != nil {
		http.Error(w, `{"result":"error","error":"encode response"}`, http.StatusInternalServerError)
	}
}

func mapPercentToSignal(servoID, percent int) (int, error) {
	rng, ok := ServoRanges[servoID]
	if !ok {
		return 0, errors.New("unknown servo id")
	}
	if percent < 0 || percent > 100 {
		return 0, errors.New("percent must be in range 0..100")
	}

	return rng.Min + ((rng.Max-rng.Min)*percent)/100, nil
}

func (s *Server) handleWS(w http.ResponseWriter, r *http.Request) {
	conn, err := ws.Upgrade(w, r)
	if err != nil {
		s.logger.Printf("websocket upgrade failed: %v", err)
		return
	}

	ok, idleCanceled := s.claimConnection(conn)
	if !ok {
		_ = conn.WriteJSON(response{
			OK:    false,
			Type:  "error",
			Error: "only one websocket client is allowed",
		})
		_ = conn.WriteClose()
		_ = conn.Close()
		return
	}

	if idleCanceled {
		if err := s.sendStop(); err != nil {
			s.logger.Printf("failed to stop idle sequence on reconnect: %v", err)
		}
	}

	defer func() {
		s.releaseConnection(conn)
		_ = conn.Close()
	}()

	conn.SetReadLimit(s.cfg.WSReadLimitBytes)
	const pongWait = 10 * time.Second
	const pingPeriod = 5 * time.Second

	if err := conn.SetReadDeadline(time.Now().Add(pongWait)); err != nil {
		s.logger.Printf("set read deadline failed: %v", err)
		return
	}
	conn.SetPongHandler(func(string) error {
		return conn.SetReadDeadline(time.Now().Add(pongWait))
	})

	go func() {
		ticker := time.NewTicker(pingPeriod)
		defer ticker.Stop()

		for range ticker.C {
			s.mu.Lock()
			isActive := s.activeConn == conn
			s.mu.Unlock()
			if !isActive {
				return
			}

			_ = conn.SetWriteDeadline(time.Now().Add(1 * time.Second))
			if err := conn.WritePing(nil); err != nil {
				s.logger.Printf("ping failed, client disconnected: %v", err)
				_ = conn.Close()
				return
			}
			_ = conn.SetWriteDeadline(time.Time{})
		}
	}()

	if err := conn.WriteJSON(response{
		OK:   true,
		Type: "connected",
		Payload: map[string]interface{}{
			"message": "controller channel ready",
		},
	}); err != nil {
		s.logger.Printf("failed to write connect ack: %v", err)
		return
	}

	for {
		payload, err := conn.ReadText()
		if err != nil {
			if !errors.Is(err, io.EOF) {
				s.logger.Printf("websocket read error: %v", err)
			}
			return
		}
		if err := conn.SetReadDeadline(time.Now().Add(pongWait)); err != nil {
			s.logger.Printf("set read deadline failed: %v", err)
			return
		}

		resp := s.handleClientPayload(payload)
		if err := conn.WriteJSON(resp); err != nil {
			s.logger.Printf("websocket write error: %v", err)
			return
		}
	}
}

func (s *Server) claimConnection(conn *ws.Conn) (ok bool, idleCanceled bool) {
	s.mu.Lock()
	defer s.mu.Unlock()

	if s.activeConn != nil {
		return false, false
	}

	if s.idleTimer != nil {
		s.idleTimer.Stop()
		s.idleTimer = nil
	}

	if s.idleSequenceCancel != nil {
		s.idleSequenceCancel()
		s.idleSequenceCancel = nil
		idleCanceled = true
	}

	s.activeConn = conn
	return true, idleCanceled
}

func (s *Server) releaseConnection(conn *ws.Conn) {
	s.mu.Lock()
	defer s.mu.Unlock()

	if s.activeConn != conn {
		return
	}

	s.activeConn = nil

	if s.idleTimer != nil {
		s.idleTimer.Stop()
	}

	if s.cfg.IdleDisconnectDelay == 0 {
		go s.onIdleTimeout()
		return
	}

	s.idleTimer = time.AfterFunc(s.cfg.IdleDisconnectDelay, s.onIdleTimeout)
}

func (s *Server) onIdleTimeout() {
	s.mu.Lock()
	if s.activeConn != nil {
		s.mu.Unlock()
		return
	}

	if s.idleSequenceCancel != nil {
		s.idleSequenceCancel()
		s.idleSequenceCancel = nil
	}

	s.idleSequenceID++
	seqID := s.idleSequenceID
	ctx, cancel := context.WithCancel(context.Background())
	s.idleSequenceCancel = cancel
	s.mu.Unlock()

	s.logger.Printf("idle timeout reached, starting idle sequence (id=%d)", seqID)
	s.runIdleSequence(ctx, seqID)

	s.mu.Lock()
	s.idleTimer = nil
	s.idleSequenceCancel = nil
	s.mu.Unlock()
}

func (s *Server) runIdleSequence(ctx context.Context, seqID int64) {
	if err := s.sendStop(); err != nil {
		s.logger.Printf("idle pre-stop failed (id=%d): %v", seqID, err)
	}
	if !sleepWithContext(ctx, 100*time.Millisecond) {
		s.logger.Printf("idle sequence canceled before first finger (id=%d)", seqID)
		return
	}

	timingMS := int(s.cfg.IdleStepDuration / time.Millisecond)

	for _, finger := range s.idlePose.Fingers {
		select {
		case <-ctx.Done():
			s.logger.Printf("idle sequence canceled (id=%d)", seqID)
			return
		default:
		}

		enriched := make([]EnrichedServo, 0, len(finger.Servos))
		for _, servo := range finger.Servos {
			enriched = append(enriched, EnrichedServo{
				ID:       servo.ID,
				Signal:   servo.Signal,
				TimingMS: timingMS,
			})
		}

		cmd, err := BuildSerialCommand(enriched, s.cfg.CommandMode)
		if err != nil {
			s.logger.Printf("idle sequence command build failed for finger=%s: %v", finger.Name, err)
			return
		}

		if err := s.serial.WriteCommand(cmd); err != nil {
			s.logger.Printf("idle sequence serial write failed for finger=%s: %v", finger.Name, err)
			return
		}
		s.rememberServoSignals(enriched)

		s.logger.Printf("idle finger=%s sent: %q", finger.Name, cmd)

		if !sleepWithContext(ctx, s.cfg.IdleStepDuration) {
			s.logger.Printf("idle sequence canceled during sleep (id=%d)", seqID)
			return
		}
	}

	s.logger.Printf("idle sequence completed (id=%d)", seqID)
}

func (s *Server) handleClientPayload(payload []byte) response {
	msgType, servos, err := ParseClientMessage(payload)
	if err != nil {
		return response{
			OK:    false,
			Type:  "error",
			Error: err.Error(),
		}
	}

	switch msgType {
	case "stop":
		return s.handleStop()
	case "move":
		return s.handleMove(servos)
	case "move_partial":
		return s.handleMove(servos)
	default:
		return response{
			OK:    false,
			Type:  "error",
			Error: "unsupported command type",
		}
	}
}

func (s *Server) handleMove(inputs []ServoInput) response {
	if err := s.cancelIdleSequence(); err != nil {
		return response{
			OK:    false,
			Type:  "error",
			Error: err.Error(),
		}
	}
	if wait := s.stopCooldownRemaining(); wait > 0 {
		time.Sleep(wait)
	}

	timingMS := int(s.cfg.SafeMoveDuration / time.Millisecond)
	normalized, err := NormalizeMove(inputs, timingMS)
	if err != nil {
		return response{
			OK:    false,
			Type:  "error",
			Error: err.Error(),
		}
	}

	changed := s.filterChangedServos(normalized)
	if len(changed) == 0 {
		return response{
			OK:      true,
			Type:    "move_ack",
			Payload: map[string]bool{"noop": true},
		}
	}

	locked, lockUntil := s.isMoveLocked()
	recoveryNeeded := s.consumeStopRecovery()
	if locked {
		// New move preempts previous trajectory on the controller board.
		if err := s.sendStopBurst(); err != nil {
			return response{
				OK:                false,
				Type:              "error",
				Error:             err.Error(),
				MotionLockedUntil: lockUntil.Format(time.RFC3339),
			}
		}
		time.Sleep(120 * time.Millisecond)
	}

	toSend := normalized
	if !locked && !recoveryNeeded {
		toSend = changed
	}

	commands, err := s.buildMoveCommands(toSend)
	if err != nil {
		return response{
			OK:    false,
			Type:  "error",
			Error: err.Error(),
		}
	}

	if err := s.writeMoveCommands(commands, recoveryNeeded); err != nil {
		return response{
			OK:    false,
			Type:  "error",
			Error: err.Error(),
		}
	}
	s.rememberServoSignals(toSend)

	extraDelay := time.Duration(0)
	if len(commands) > 1 {
		extraDelay = time.Duration(len(commands)-1) * s.cfg.CommandBatchDelay
	}
	lockUntil = time.Now().Add(s.cfg.SafeMoveDuration + extraDelay)
	s.mu.Lock()
	s.motionLockedUntil = lockUntil
	s.stoppedUntil = time.Time{}
	s.mu.Unlock()

	joined := strings.Join(commands, "")

	return response{
		OK:                true,
		Type:              "move_ack",
		MotionLockedUntil: lockUntil.Format(time.RFC3339),
		SerialCommand:     joined,
		SerialCommands:    commands,
		Payload:           toSend,
	}
}

func (s *Server) buildMoveCommands(servos []EnrichedServo) ([]string, error) {
	if len(servos) == 0 {
		return nil, errors.New("servo list is empty")
	}

	batchSize := s.cfg.CommandBatchSize
	if batchSize <= 0 || batchSize >= len(servos) {
		batchSize = len(servos)
	}

	batches := splitServoBatches(servos, batchSize)
	out := make([]string, 0, len(batches))

	for _, batch := range batches {
		cmd, err := BuildSerialCommand(batch, s.cfg.CommandMode)
		if err != nil {
			return nil, err
		}
		out = append(out, cmd)
	}

	return out, nil
}

func splitServoBatches(servos []EnrichedServo, batchSize int) [][]EnrichedServo {
	if len(servos) == 0 {
		return nil
	}
	if batchSize <= 0 || batchSize >= len(servos) {
		return [][]EnrichedServo{servos}
	}

	out := make([][]EnrichedServo, 0, (len(servos)+batchSize-1)/batchSize)
	for i := 0; i < len(servos); i += batchSize {
		end := i + batchSize
		if end > len(servos) {
			end = len(servos)
		}
		out = append(out, servos[i:end])
	}
	return out
}

func (s *Server) handleStop() response {
	if err := s.cancelIdleSequence(); err != nil {
		return response{
			OK:    false,
			Type:  "error",
			Error: err.Error(),
		}
	}
	if err := s.sendStopBurst(); err != nil {
		return response{
			OK:    false,
			Type:  "error",
			Error: err.Error(),
		}
	}

	return response{
		OK:            true,
		Type:          "stop_ack",
		SerialCommand: "#STOP\\r\\n",
		Payload: map[string]bool{
			"stopped": true,
		},
	}
}

func (s *Server) handleReset() response {
	if err := s.cancelIdleSequence(); err != nil {
		return response{
			OK:    false,
			Type:  "error",
			Error: err.Error(),
		}
	}
	if wait := s.stopCooldownRemaining(); wait > 0 {
		time.Sleep(wait)
	}

	idleServos, err := NormalizeMove(s.flattenIdlePose(), int(s.cfg.SafeMoveDuration/time.Millisecond))
	if err != nil {
		return response{
			OK:    false,
			Type:  "error",
			Error: err.Error(),
		}
	}

	changed := s.filterChangedServos(idleServos)
	if len(changed) == 0 {
		return response{
			OK:      true,
			Type:    "reset_ack",
			Payload: map[string]bool{"noop": true, "idle": true},
		}
	}

	locked, _ := s.isMoveLocked()
	recoveryNeeded := s.consumeStopRecovery()
	if locked {
		if err := s.sendStopBurst(); err != nil {
			return response{
				OK:    false,
				Type:  "error",
				Error: err.Error(),
			}
		}
		time.Sleep(120 * time.Millisecond)
	}

	toSend := idleServos
	if !locked && !recoveryNeeded {
		toSend = changed
	}

	commands, err := s.buildMoveCommands(toSend)
	if err != nil {
		return response{
			OK:    false,
			Type:  "error",
			Error: err.Error(),
		}
	}

	if err := s.writeMoveCommands(commands, recoveryNeeded); err != nil {
		return response{
			OK:    false,
			Type:  "error",
			Error: err.Error(),
		}
	}
	s.rememberServoSignals(toSend)

	extraDelay := time.Duration(0)
	if len(commands) > 1 {
		extraDelay = time.Duration(len(commands)-1) * s.cfg.CommandBatchDelay
	}
	lockUntil := time.Now().Add(s.cfg.SafeMoveDuration + extraDelay)
	s.mu.Lock()
	s.motionLockedUntil = lockUntil
	s.stoppedUntil = time.Time{}
	s.mu.Unlock()

	return response{
		OK:                true,
		Type:              "reset_ack",
		MotionLockedUntil: lockUntil.Format(time.RFC3339),
		SerialCommands:    commands,
		SerialCommand:     strings.Join(commands, ""),
		Payload:           toSend,
	}
}

func (s *Server) sendStopBurst() error {
	const stopBurstCount = 4
	const stopBurstDelay = 50 * time.Millisecond

	for i := 0; i < stopBurstCount; i++ {
		if err := s.sendStop(); err != nil {
			return err
		}
		if i < stopBurstCount-1 {
			time.Sleep(stopBurstDelay)
		}
	}
	return nil
}

func (s *Server) sendStop() error {
	if err := s.serial.WriteCommand("#STOP\r\n"); err != nil {
		return err
	}
	s.mu.Lock()
	s.motionLockedUntil = time.Time{}
	s.stoppedUntil = time.Now().Add(stopSettleDelay)
	s.stopRecoveryNeeded = true
	s.lastServoSignals = make(map[int]int)
	s.mu.Unlock()
	return nil
}

func (s *Server) stopCooldownRemaining() time.Duration {
	s.mu.Lock()
	defer s.mu.Unlock()

	if s.stoppedUntil.IsZero() {
		return 0
	}

	remaining := time.Until(s.stoppedUntil)
	if remaining <= 0 {
		s.stoppedUntil = time.Time{}
		return 0
	}

	return remaining
}

func (s *Server) consumeStopRecovery() bool {
	s.mu.Lock()
	defer s.mu.Unlock()

	needed := s.stopRecoveryNeeded
	s.stopRecoveryNeeded = false
	return needed
}

func (s *Server) writeMoveCommands(commands []string, recoveryNeeded bool) error {
	attempts := 1
	if recoveryNeeded {
		attempts = stopRecoveryAttempts
	}

	for attempt := 0; attempt < attempts; attempt++ {
		for i, cmd := range commands {
			if err := s.serial.WriteCommand(cmd); err != nil {
				return err
			}
			if i < len(commands)-1 && s.cfg.CommandBatchDelay > 0 {
				time.Sleep(s.cfg.CommandBatchDelay)
			}
		}
		if recoveryNeeded && attempt < attempts-1 {
			time.Sleep(stopRecoveryDelay)
		}
	}

	return nil
}

func (s *Server) flattenIdlePose() []ServoInput {
	out := make([]ServoInput, 0, ExpectedServoCount)
	for _, finger := range s.idlePose.Fingers {
		out = append(out, finger.Servos...)
	}
	return out
}

func (s *Server) filterChangedServos(servos []EnrichedServo) []EnrichedServo {
	s.mu.Lock()
	defer s.mu.Unlock()

	out := make([]EnrichedServo, 0, len(servos))
	for _, servo := range servos {
		if lastSignal, ok := s.lastServoSignals[servo.ID]; ok && lastSignal == servo.Signal {
			continue
		}
		out = append(out, servo)
	}
	return out
}

func (s *Server) rememberServoSignals(servos []EnrichedServo) {
	s.mu.Lock()
	defer s.mu.Unlock()

	for _, servo := range servos {
		s.lastServoSignals[servo.ID] = servo.Signal
	}
}

func (s *Server) cancelIdleSequence() error {
	s.mu.Lock()
	defer s.mu.Unlock()

	if s.idleTimer != nil {
		s.idleTimer.Stop()
		s.idleTimer = nil
	}
	if s.idleSequenceCancel != nil {
		s.idleSequenceCancel()
		s.idleSequenceCancel = nil
	}
	return nil
}

func (s *Server) isMoveLocked() (locked bool, lockUntil time.Time) {
	s.mu.Lock()
	defer s.mu.Unlock()

	if s.motionLockedUntil.IsZero() {
		return false, time.Time{}
	}

	if time.Now().After(s.motionLockedUntil) {
		return false, time.Time{}
	}

	return true, s.motionLockedUntil
}

func sleepWithContext(ctx context.Context, d time.Duration) bool {
	timer := time.NewTimer(d)
	defer timer.Stop()

	select {
	case <-ctx.Done():
		return false
	case <-timer.C:
		return true
	}
}

func (s *Server) Close() error {
	var errs []error

	s.mu.Lock()
	if s.idleTimer != nil {
		s.idleTimer.Stop()
		s.idleTimer = nil
	}
	if s.idleSequenceCancel != nil {
		s.idleSequenceCancel()
		s.idleSequenceCancel = nil
	}
	if s.activeConn != nil {
		_ = s.activeConn.WriteClose()
		_ = s.activeConn.Close()
		s.activeConn = nil
	}
	s.mu.Unlock()

	if err := s.serial.Close(); err != nil {
		errs = append(errs, err)
	}

	if len(errs) == 0 {
		return nil
	}

	raw, _ := json.Marshal(errs)
	return errors.New(string(raw))
}
