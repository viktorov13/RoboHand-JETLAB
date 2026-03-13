package serialio

import (
	"fmt"
	"log"
	"os"
	"os/exec"
	"runtime"
	"sync"
)

type CommandWriter interface {
	WriteCommand(cmd string) error
	Close() error
}

func New(portName string, baud int, dryRun bool, logger *log.Logger) (CommandWriter, error) {
	if dryRun {
		return &dryRunWriter{logger: logger}, nil
	}

	if err := configurePort(portName, baud); err != nil {
		logger.Printf("warning: serial stty setup skipped for %s: %v", portName, err)
	}

	f, err := os.OpenFile(portName, os.O_RDWR, 0)
	if err != nil {
		return nil, fmt.Errorf("open serial device %q: %w", portName, err)
	}

	return &portWriter{file: f}, nil
}

type portWriter struct {
	mu   sync.Mutex
	file *os.File
}

func (w *portWriter) WriteCommand(cmd string) error {
	w.mu.Lock()
	defer w.mu.Unlock()

	if w.file == nil {
		return fmt.Errorf("serial device is closed")
	}

	_, err := w.file.Write([]byte(cmd))
	if err != nil {
		return fmt.Errorf("write to serial: %w", err)
	}
	return nil
}

func (w *portWriter) Close() error {
	w.mu.Lock()
	defer w.mu.Unlock()
	if w.file == nil {
		return nil
	}
	err := w.file.Close()
	w.file = nil
	return err
}

type dryRunWriter struct {
	mu     sync.Mutex
	logger *log.Logger
}

func (w *dryRunWriter) WriteCommand(cmd string) error {
	w.mu.Lock()
	defer w.mu.Unlock()
	w.logger.Printf("[DRY_RUN] serial << %q", cmd)
	return nil
}

func (w *dryRunWriter) Close() error {
	return nil
}

func configurePort(portName string, baud int) error {
	var variants [][]string
	if runtime.GOOS == "darwin" {
		variants = [][]string{
			{"-f", portName, fmt.Sprintf("%d", baud), "cs8", "-cstopb", "-parenb", "raw"},
			{"-f", portName, fmt.Sprintf("%d", baud), "raw", "-echo"},
			{"-f", portName, fmt.Sprintf("%d", baud)},
		}
	} else {
		variants = [][]string{
			{"-F", portName, fmt.Sprintf("%d", baud), "cs8", "-cstopb", "-parenb", "raw"},
			{"-F", portName, fmt.Sprintf("%d", baud), "raw", "-echo"},
			{"-F", portName, fmt.Sprintf("%d", baud)},
		}
	}

	var lastErr error
	var lastOut []byte
	for _, args := range variants {
		cmd := exec.Command("stty", args...)
		out, err := cmd.CombinedOutput()
		if err == nil {
			return nil
		}
		lastErr = err
		lastOut = out
	}

	return fmt.Errorf("configure serial port via stty: %w (%s)", lastErr, string(lastOut))
}
