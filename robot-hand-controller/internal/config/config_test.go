package config

import "testing"

func TestLoadIgnoresMacOSUnix2003CommandMode(t *testing.T) {
	t.Setenv("DRY_RUN", "true")
	t.Setenv("COMMAND_MODE", "unix2003")
	t.Setenv("ROBOT_COMMAND_MODE", "")

	cfg, err := Load()
	if err != nil {
		t.Fatalf("Load() unexpected error: %v", err)
	}

	if cfg.CommandMode != CommandModeSingleT {
		t.Fatalf("CommandMode = %q, want %q", cfg.CommandMode, CommandModeSingleT)
	}
}

func TestLoadPrefersRobotCommandMode(t *testing.T) {
	t.Setenv("DRY_RUN", "true")
	t.Setenv("COMMAND_MODE", "unix2003")
	t.Setenv("ROBOT_COMMAND_MODE", CommandModePerServoT)

	cfg, err := Load()
	if err != nil {
		t.Fatalf("Load() unexpected error: %v", err)
	}

	if cfg.CommandMode != CommandModePerServoT {
		t.Fatalf("CommandMode = %q, want %q", cfg.CommandMode, CommandModePerServoT)
	}
}
