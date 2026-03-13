package controller

import (
	"testing"

	"robot-hand-controller/internal/config"
)

func TestNormalizeMove(t *testing.T) {
	input := make([]ServoInput, 0, ExpectedServoCount)
	for i := 1; i <= ExpectedServoCount; i++ {
		rng := ServoRanges[i]
		input = append(input, ServoInput{
			ID:     i,
			Signal: (rng.Min + rng.Max) / 2,
		})
	}

	got, err := NormalizeMove(input, 5000)
	if err != nil {
		t.Fatalf("NormalizeMove() unexpected error: %v", err)
	}
	if len(got) != ExpectedServoCount {
		t.Fatalf("NormalizeMove() len=%d want=%d", len(got), ExpectedServoCount)
	}
	if got[0].TimingMS != 5000 {
		t.Fatalf("NormalizeMove() timing=%d want=5000", got[0].TimingMS)
	}
}

func TestNormalizeMovePartial(t *testing.T) {
	got, err := NormalizeMove([]ServoInput{
		{ID: 5, Signal: 2100},
	}, 5000)
	if err != nil {
		t.Fatalf("NormalizeMove() unexpected error: %v", err)
	}
	if len(got) != 1 {
		t.Fatalf("NormalizeMove() len=%d want=1", len(got))
	}
	if got[0].ID != 5 || got[0].Signal != 2100 {
		t.Fatalf("NormalizeMove() got=%+v", got[0])
	}
}

func TestBuildSerialCommandPerServoTiming(t *testing.T) {
	cmd, err := BuildSerialCommand([]EnrichedServo{
		{ID: 1, Signal: 700, TimingMS: 5000},
		{ID: 2, Signal: 1400, TimingMS: 5000},
	}, config.CommandModePerServoT)
	if err != nil {
		t.Fatalf("BuildSerialCommand() unexpected error: %v", err)
	}

	want := "#1P700T5000#2P1400T5000\r\n"
	if cmd != want {
		t.Fatalf("BuildSerialCommand()=%q want=%q", cmd, want)
	}
}

func TestBuildSerialCommandSingleTiming(t *testing.T) {
	cmd, err := BuildSerialCommand([]EnrichedServo{
		{ID: 1, Signal: 700, TimingMS: 5000},
		{ID: 2, Signal: 1400, TimingMS: 5000},
	}, config.CommandModeSingleT)
	if err != nil {
		t.Fatalf("BuildSerialCommand() unexpected error: %v", err)
	}

	want := "#1P700#2P1400T5000\r\n"
	if cmd != want {
		t.Fatalf("BuildSerialCommand()=%q want=%q", cmd, want)
	}
}

func TestNormalizeMove_PerServoRangeViolation(t *testing.T) {
	input := make([]ServoInput, 0, ExpectedServoCount)
	for i := 1; i <= ExpectedServoCount; i++ {
		rng := ServoRanges[i]
		signal := (rng.Min + rng.Max) / 2
		if i == 14 {
			signal = 400 // out of S14 range (100..200)
		}
		input = append(input, ServoInput{
			ID:     i,
			Signal: signal,
		})
	}

	_, err := NormalizeMove(input, 5000)
	if err == nil {
		t.Fatalf("NormalizeMove() expected range validation error, got nil")
	}
}

func TestNormalizeMove_Empty(t *testing.T) {
	_, err := NormalizeMove(nil, 5000)
	if err == nil {
		t.Fatalf("NormalizeMove() expected empty-input error, got nil")
	}
}
