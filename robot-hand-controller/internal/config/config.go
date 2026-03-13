package config

import (
	"errors"
	"fmt"
	"os"
	"strconv"
	"strings"
	"time"
)

type Config struct {
	ListenAddr          string
	WSPath              string
	SerialPort          string
	SerialBaud          int
	DryRun              bool
	CommandMode         string
	CommandBatchSize    int
	CommandBatchDelay   time.Duration
	SafeMoveDuration    time.Duration
	IdleDisconnectDelay time.Duration
	IdleStepDuration    time.Duration
	IdlePosePath        string
	WSReadLimitBytes    int64
}

const (
	CommandModePerServoT = "per-servo-t"
	CommandModeSingleT   = "single-t"
)

func Load() (Config, error) {
	cfg := Config{
		ListenAddr:          envOrDefault("LISTEN_ADDR", ":8081"),
		WSPath:              envOrDefault("WS_PATH", "/ws"),
		SerialPort:          strings.TrimSpace(os.Getenv("SERIAL_PORT")),
		SerialBaud:          envIntOrDefault("SERIAL_BAUD", 9600),
		DryRun:              envBoolOrDefault("DRY_RUN", false),
		CommandMode:         commandModeFromEnv(),
		CommandBatchSize:    envIntOrDefault("COMMAND_BATCH_SIZE", 0),
		CommandBatchDelay:   time.Duration(envIntOrDefault("COMMAND_BATCH_DELAY_MS", 50)) * time.Millisecond,
		SafeMoveDuration:    time.Duration(envIntOrDefault("SAFE_MOVE_MS", 5000)) * time.Millisecond,
		IdleDisconnectDelay: time.Duration(envIntOrDefault("IDLE_WAIT_SECONDS", 30)) * time.Second,
		IdleStepDuration:    time.Duration(envIntOrDefault("IDLE_STEP_MS", 5000)) * time.Millisecond,
		IdlePosePath:        envOrDefault("IDLE_POSE_PATH", "config/idle_pose.json"),
		WSReadLimitBytes:    int64(envIntOrDefault("WS_READ_LIMIT_BYTES", 1<<20)),
	}

	if cfg.WSPath == "" || cfg.WSPath[0] != '/' {
		return Config{}, errors.New("WS_PATH must start with '/'")
	}
	if cfg.SerialBaud <= 0 {
		return Config{}, errors.New("SERIAL_BAUD must be > 0")
	}
	if !cfg.DryRun && cfg.SerialPort == "" {
		return Config{}, errors.New("SERIAL_PORT is required when DRY_RUN=false")
	}
	if cfg.SafeMoveDuration <= 0 {
		return Config{}, errors.New("SAFE_MOVE_MS must be > 0")
	}
	if cfg.CommandBatchSize < 0 {
		return Config{}, errors.New("COMMAND_BATCH_SIZE must be >= 0")
	}
	if cfg.CommandBatchDelay < 0 {
		return Config{}, errors.New("COMMAND_BATCH_DELAY_MS must be >= 0")
	}
	if cfg.IdleDisconnectDelay < 0 {
		return Config{}, errors.New("IDLE_WAIT_SECONDS must be >= 0")
	}
	if cfg.IdleStepDuration <= 0 {
		return Config{}, errors.New("IDLE_STEP_MS must be > 0")
	}
	if cfg.WSReadLimitBytes <= 0 {
		return Config{}, errors.New("WS_READ_LIMIT_BYTES must be > 0")
	}

	switch cfg.CommandMode {
	case CommandModePerServoT, CommandModeSingleT:
	default:
		return Config{}, fmt.Errorf("unsupported COMMAND_MODE: %s", cfg.CommandMode)
	}

	return cfg, nil
}

func envOrDefault(key, def string) string {
	val := strings.TrimSpace(os.Getenv(key))
	if val == "" {
		return def
	}
	return val
}

func envIntOrDefault(key string, def int) int {
	val := strings.TrimSpace(os.Getenv(key))
	if val == "" {
		return def
	}

	parsed, err := strconv.Atoi(val)
	if err != nil {
		return def
	}
	return parsed
}

func envBoolOrDefault(key string, def bool) bool {
	val := strings.TrimSpace(strings.ToLower(os.Getenv(key)))
	if val == "" {
		return def
	}
	switch val {
	case "1", "true", "yes", "y", "on":
		return true
	case "0", "false", "no", "n", "off":
		return false
	default:
		return def
	}
}

func commandModeFromEnv() string {
	for _, key := range []string{"ROBOT_COMMAND_MODE", "COMMAND_MODE"} {
		value := strings.TrimSpace(os.Getenv(key))
		if value == "" {
			continue
		}

		if key == "COMMAND_MODE" && value == "unix2003" {
			continue
		}

		return value
	}

	return CommandModeSingleT
}
