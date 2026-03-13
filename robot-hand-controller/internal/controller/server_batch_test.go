package controller

import "testing"

func TestSplitServoBatches(t *testing.T) {
	in := []EnrichedServo{
		{ID: 1, Signal: 700, TimingMS: 5000},
		{ID: 2, Signal: 600, TimingMS: 5000},
		{ID: 3, Signal: 1200, TimingMS: 5000},
		{ID: 4, Signal: 1000, TimingMS: 5000},
		{ID: 5, Signal: 1100, TimingMS: 5000},
		{ID: 6, Signal: 1700, TimingMS: 5000},
	}

	got := splitServoBatches(in, 4)
	if len(got) != 2 {
		t.Fatalf("splitServoBatches() batches=%d want=2", len(got))
	}
	if len(got[0]) != 4 || len(got[1]) != 2 {
		t.Fatalf("splitServoBatches() lens=%d,%d want=4,2", len(got[0]), len(got[1]))
	}
	if got[0][0].ID != 1 || got[1][0].ID != 5 {
		t.Fatalf("splitServoBatches() unexpected IDs")
	}
}
