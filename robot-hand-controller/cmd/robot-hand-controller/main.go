package main

import (
	"context"
	"errors"
	"log"
	"net/http"
	"os"
	"os/signal"
	"path/filepath"
	"syscall"
	"time"

	"robot-hand-controller/internal/config"
	"robot-hand-controller/internal/controller"
	"robot-hand-controller/internal/serialio"
)

func main() {
	logger := log.New(os.Stdout, "[robot-hand-controller] ", log.LstdFlags|log.Lmicroseconds)

	cfg, err := config.Load()
	if err != nil {
		logger.Fatalf("load config: %v", err)
	}

	idlePosePath := cfg.IdlePosePath
	if !filepath.IsAbs(idlePosePath) {
		if cwd, err := os.Getwd(); err == nil {
			idlePosePath = filepath.Join(cwd, idlePosePath)
		}
	}

	idlePose, err := controller.LoadIdlePose(idlePosePath)
	if err != nil {
		logger.Fatalf("load idle pose: %v", err)
	}

	writer, err := serialio.New(cfg.SerialPort, cfg.SerialBaud, cfg.DryRun, logger)
	if err != nil {
		logger.Fatalf("init serial writer: %v", err)
	}

	srv := controller.New(cfg, logger, writer, idlePose)

	httpServer := &http.Server{
		Addr:              cfg.ListenAddr,
		Handler:           srv.Routes(),
		ReadHeaderTimeout: 10 * time.Second,
	}

	logger.Printf("listen_addr=%s ws_path=%s serial_port=%q serial_baud=%d dry_run=%t command_mode=%s idle_delay=%s safe_move=%s",
		cfg.ListenAddr,
		cfg.WSPath,
		cfg.SerialPort,
		cfg.SerialBaud,
		cfg.DryRun,
		cfg.CommandMode,
		cfg.IdleDisconnectDelay,
		cfg.SafeMoveDuration,
	)
	logger.Printf("command_batch_size=%d command_batch_delay=%s", cfg.CommandBatchSize, cfg.CommandBatchDelay)

	go func() {
		if err := httpServer.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			logger.Fatalf("http server: %v", err)
		}
	}()

	stop := make(chan os.Signal, 1)
	signal.Notify(stop, syscall.SIGINT, syscall.SIGTERM)
	<-stop

	logger.Printf("shutdown requested")

	shutdownCtx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()

	if err := httpServer.Shutdown(shutdownCtx); err != nil {
		logger.Printf("http shutdown: %v", err)
	}

	if err := srv.Close(); err != nil {
		logger.Printf("controller close: %v", err)
	}
}
