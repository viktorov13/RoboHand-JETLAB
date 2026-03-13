package controller

import (
	"bytes"
	"encoding/json"
	"io"
	"log"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"

	"robot-hand-controller/internal/config"
)

type stubCommandWriter struct {
	commands []string
}

func (w *stubCommandWriter) WriteCommand(cmd string) error {
	w.commands = append(w.commands, cmd)
	return nil
}

func (w *stubCommandWriter) Close() error {
	return nil
}

func TestStatusEndpoint(t *testing.T) {
	server, _ := newHTTPTestServer()

	req := httptest.NewRequest(http.MethodGet, "/status", nil)
	rec := httptest.NewRecorder()

	server.Routes().ServeHTTP(rec, req)

	if rec.Code != http.StatusOK {
		t.Fatalf("status code = %d, want %d", rec.Code, http.StatusOK)
	}

	var body struct {
		Status string `json:"status"`
	}
	if err := json.NewDecoder(rec.Body).Decode(&body); err != nil {
		t.Fatalf("decode response: %v", err)
	}
	if body.Status != "online" {
		t.Fatalf("status = %q, want %q", body.Status, "online")
	}
}

func TestServoEndpointMapsPercentToSignal(t *testing.T) {
	server, writer := newHTTPTestServer()

	payload := `{"servos":[{"servo":1,"position":100}],"time":1000}`
	req := httptest.NewRequest(http.MethodPost, "/servo", strings.NewReader(payload))
	req.Header.Set("Content-Type", "application/json")
	rec := httptest.NewRecorder()

	server.Routes().ServeHTTP(rec, req)

	if rec.Code != http.StatusOK {
		t.Fatalf("status code = %d, want %d, body=%s", rec.Code, http.StatusOK, rec.Body.String())
	}
	if len(writer.commands) != 1 {
		t.Fatalf("commands sent = %d, want 1", len(writer.commands))
	}
	if got, want := writer.commands[0], "#1P950T1000\r\n"; got != want {
		t.Fatalf("command = %q, want %q", got, want)
	}
}

func TestActionEndpointStop(t *testing.T) {
	server, writer := newHTTPTestServer()

	body := bytes.NewBufferString(`{"action":"stop"}`)
	req := httptest.NewRequest(http.MethodPost, "/action", body)
	rec := httptest.NewRecorder()

	server.Routes().ServeHTTP(rec, req)

	if rec.Code != http.StatusOK {
		t.Fatalf("status code = %d, want %d", rec.Code, http.StatusOK)
	}
	if len(writer.commands) != 4 {
		t.Fatalf("stop burst writes = %d, want 4", len(writer.commands))
	}
	for i, cmd := range writer.commands {
		if cmd != "#STOP\r\n" {
			t.Fatalf("command[%d] = %q, want %q", i, cmd, "#STOP\r\n")
		}
	}
}

func TestServoEndpointStillMovesAfterStop(t *testing.T) {
	server, writer := newHTTPTestServer()

	stopReq := httptest.NewRequest(http.MethodPost, "/action", bytes.NewBufferString(`{"action":"stop"}`))
	stopRec := httptest.NewRecorder()
	server.Routes().ServeHTTP(stopRec, stopReq)

	moveReq := httptest.NewRequest(http.MethodPost, "/servo", strings.NewReader(`{"servos":[{"servo":1,"position":100}],"time":1000}`))
	moveReq.Header.Set("Content-Type", "application/json")
	moveRec := httptest.NewRecorder()
	server.Routes().ServeHTTP(moveRec, moveReq)

	if stopRec.Code != http.StatusOK {
		t.Fatalf("stop status code = %d, want %d", stopRec.Code, http.StatusOK)
	}
	if moveRec.Code != http.StatusOK {
		t.Fatalf("move status code = %d, want %d, body=%s", moveRec.Code, http.StatusOK, moveRec.Body.String())
	}
	if len(writer.commands) != 6 {
		t.Fatalf("commands sent = %d, want 6", len(writer.commands))
	}
	if got, want := writer.commands[4], "#1P950T1000\r\n"; got != want {
		t.Fatalf("move command after stop = %q, want %q", got, want)
	}
	if got, want := writer.commands[5], "#1P950T1000\r\n"; got != want {
		t.Fatalf("recovery move command after stop = %q, want %q", got, want)
	}
}

func TestActionEndpointResetMovesToIdlePose(t *testing.T) {
	server, writer := newHTTPTestServer()

	body := bytes.NewBufferString(`{"action":"reset"}`)
	req := httptest.NewRequest(http.MethodPost, "/action", body)
	rec := httptest.NewRecorder()

	server.Routes().ServeHTTP(rec, req)

	if rec.Code != http.StatusOK {
		t.Fatalf("status code = %d, want %d, body=%s", rec.Code, http.StatusOK, rec.Body.String())
	}
	if len(writer.commands) != 1 {
		t.Fatalf("commands sent = %d, want 1", len(writer.commands))
	}
	if got, want := writer.commands[0], "#1P600T1000\r\n"; got != want {
		t.Fatalf("command = %q, want %q", got, want)
	}
}

func TestServoEndpointSkipsUnchangedMove(t *testing.T) {
	server, writer := newHTTPTestServer()

	payload := `{"servos":[{"servo":1,"position":100}],"time":1000}`
	req1 := httptest.NewRequest(http.MethodPost, "/servo", strings.NewReader(payload))
	req1.Header.Set("Content-Type", "application/json")
	rec1 := httptest.NewRecorder()
	server.Routes().ServeHTTP(rec1, req1)

	req2 := httptest.NewRequest(http.MethodPost, "/servo", strings.NewReader(payload))
	req2.Header.Set("Content-Type", "application/json")
	rec2 := httptest.NewRecorder()
	server.Routes().ServeHTTP(rec2, req2)

	if rec1.Code != http.StatusOK || rec2.Code != http.StatusOK {
		t.Fatalf("status codes = %d, %d; want both %d", rec1.Code, rec2.Code, http.StatusOK)
	}
	if len(writer.commands) != 1 {
		t.Fatalf("commands sent = %d, want 1", len(writer.commands))
	}
}

func newHTTPTestServer() (*Server, *stubCommandWriter) {
	writer := &stubCommandWriter{}
	cfg := config.Config{
		ListenAddr:          "127.0.0.1:8080",
		WSPath:              "/ws",
		DryRun:              true,
		CommandMode:         config.CommandModeSingleT,
		CommandBatchSize:    0,
		CommandBatchDelay:   0,
		SafeMoveDuration:    time.Second,
		IdleDisconnectDelay: 30 * time.Second,
		IdleStepDuration:    time.Second,
		IdlePosePath:        "config/idle_pose.json",
		WSReadLimitBytes:    1 << 20,
	}

	idlePose := IdlePose{
		Fingers: []FingerPose{
			{
				Name:   "thumb",
				Servos: []ServoInput{{ID: 1, Signal: 600}},
			},
		},
	}

	server := New(cfg, log.New(io.Discard, "", 0), writer, idlePose)
	return server, writer
}
