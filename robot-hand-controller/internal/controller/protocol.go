package controller

import (
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"sort"
	"strconv"
	"strings"

	"robot-hand-controller/internal/config"
)

const (
	ExpectedServoCount = 21
)

type ServoRange struct {
	Min int
	Max int
}

// ServoRanges are taken from Диапазоны_вращения_сервоприводов.xlsx.
var ServoRanges = map[int]ServoRange{
	1:  {Min: 600, Max: 950},
	2:  {Min: 600, Max: 1700},
	3:  {Min: 1200, Max: 2000},
	4:  {Min: 1100, Max: 1900},
	5:  {Min: 1100, Max: 2100},
	6:  {Min: 1100, Max: 2300},
	7:  {Min: 1200, Max: 1700},
	8:  {Min: 1500, Max: 2400},
	9:  {Min: 700, Max: 1900},
	10: {Min: 500, Max: 2300},
	11: {Min: 1000, Max: 1900},
	12: {Min: 1000, Max: 2000},
	13: {Min: 1000, Max: 2300},
	14: {Min: 1000, Max: 2000},
	15: {Min: 1200, Max: 1900},
	16: {Min: 1000, Max: 2200},
	17: {Min: 800, Max: 2000},
	18: {Min: 1100, Max: 2000},
	19: {Min: 500, Max: 1000},
	20: {Min: 1000, Max: 1900},
	21: {Min: 700, Max: 1500},
}

type ServoInput struct {
	ID     int `json:"id"`
	Signal int `json:"signal"`
}

type EnrichedServo struct {
	ID       int `json:"id"`
	Signal   int `json:"signal"`
	TimingMS int `json:"timing_ms"`
}

type ClientEnvelope struct {
	Type    string       `json:"type"`
	Command string       `json:"command"`
	Servos  []ServoInput `json:"servos"`
}

type IdlePose struct {
	Fingers []FingerPose `json:"fingers"`
}

type FingerPose struct {
	Name   string       `json:"name"`
	Servos []ServoInput `json:"servos"`
}

func ParseClientMessage(payload []byte) (messageType string, servos []ServoInput, err error) {
	trimmed := strings.TrimSpace(string(payload))
	if trimmed == "" {
		return "", nil, errors.New("empty payload")
	}

	if strings.HasPrefix(trimmed, "[") {
		var arr []ServoInput
		if err := json.Unmarshal([]byte(trimmed), &arr); err != nil {
			return "", nil, fmt.Errorf("parse move array: %w", err)
		}
		return "move", arr, nil
	}

	var env ClientEnvelope
	if err := json.Unmarshal([]byte(trimmed), &env); err != nil {
		return "", nil, fmt.Errorf("parse json object: %w", err)
	}

	kind := strings.ToLower(strings.TrimSpace(env.Type))
	if kind == "" {
		kind = strings.ToLower(strings.TrimSpace(env.Command))
	}

	switch kind {
	case "stop":
		return "stop", nil, nil
	case "move":
		return "move", env.Servos, nil
	case "move_partial":
		return "move_partial", env.Servos, nil
	}

	if len(env.Servos) > 0 {
		return "move", env.Servos, nil
	}

	return "", nil, errors.New("unknown command type")
}

func NormalizeMove(inputs []ServoInput, timingMS int) ([]EnrichedServo, error) {
	if len(inputs) == 0 || len(inputs) > ExpectedServoCount {
		return nil, fmt.Errorf("expected 1..%d servo items, got %d", ExpectedServoCount, len(inputs))
	}

	seen := make(map[int]struct{}, len(inputs))
	out := make([]EnrichedServo, 0, len(inputs))

	for _, s := range inputs {
		if s.ID < 1 || s.ID > ExpectedServoCount {
			return nil, fmt.Errorf("servo id %d is out of range 1..%d", s.ID, ExpectedServoCount)
		}
		if _, ok := seen[s.ID]; ok {
			return nil, fmt.Errorf("duplicate servo id %d", s.ID)
		}
		seen[s.ID] = struct{}{}

		if err := validateServoSignal(s.ID, s.Signal); err != nil {
			return nil, err
		}

		out = append(out, EnrichedServo{
			ID:       s.ID,
			Signal:   s.Signal,
			TimingMS: timingMS,
		})
	}

	sort.Slice(out, func(i, j int) bool {
		return out[i].ID < out[j].ID
	})

	return out, nil
}

func BuildSerialCommand(servos []EnrichedServo, commandMode string) (string, error) {
	if len(servos) == 0 {
		return "", errors.New("servo list is empty")
	}

	var b strings.Builder

	for _, s := range servos {
		if s.ID < 1 || s.ID > ExpectedServoCount {
			return "", fmt.Errorf("servo id %d is out of range", s.ID)
		}
		if err := validateServoSignal(s.ID, s.Signal); err != nil {
			return "", err
		}

		b.WriteString("#")
		b.WriteString(strconv.Itoa(s.ID))
		b.WriteString("P")
		b.WriteString(strconv.Itoa(s.Signal))
		if commandMode == config.CommandModePerServoT {
			b.WriteString("T")
			b.WriteString(strconv.Itoa(s.TimingMS))
		}
	}

	if commandMode == config.CommandModeSingleT {
		b.WriteString("T")
		b.WriteString(strconv.Itoa(servos[0].TimingMS))
	}

	b.WriteString("\r\n")
	return b.String(), nil
}

func LoadIdlePose(path string) (IdlePose, error) {
	raw, err := os.ReadFile(path)
	if err != nil {
		return IdlePose{}, fmt.Errorf("read idle pose file %q: %w", path, err)
	}

	var pose IdlePose
	if err := json.Unmarshal(raw, &pose); err != nil {
		return IdlePose{}, fmt.Errorf("parse idle pose file: %w", err)
	}

	if len(pose.Fingers) == 0 {
		return IdlePose{}, errors.New("idle pose has no finger definitions")
	}

	for idx, finger := range pose.Fingers {
		if strings.TrimSpace(finger.Name) == "" {
			return IdlePose{}, fmt.Errorf("idle pose finger #%d has empty name", idx+1)
		}
		if len(finger.Servos) == 0 {
			return IdlePose{}, fmt.Errorf("idle pose finger %q has no servos", finger.Name)
		}
		for _, servo := range finger.Servos {
			if servo.ID < 1 || servo.ID > ExpectedServoCount {
				return IdlePose{}, fmt.Errorf("idle pose finger %q has invalid servo id %d", finger.Name, servo.ID)
			}
			if err := validateServoSignal(servo.ID, servo.Signal); err != nil {
				return IdlePose{}, fmt.Errorf("idle pose finger %q has invalid signal %d for servo %d: %w", finger.Name, servo.Signal, servo.ID, err)
			}
		}
	}

	return pose, nil
}

func validateServoSignal(servoID int, signal int) error {
	rng, ok := ServoRanges[servoID]
	if !ok {
		return fmt.Errorf("no configured range for servo %d", servoID)
	}
	if signal < rng.Min || signal > rng.Max {
		return fmt.Errorf("servo %d signal %d is out of range %d..%d", servoID, signal, rng.Min, rng.Max)
	}
	return nil
}
